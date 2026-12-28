"""Offline checks for evidence, CI summary and provider fallback."""
import io
import json
import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import ai_test_agent as agent


class AgentTest(unittest.TestCase):
    def setUp(self):
        workspace = tempfile.TemporaryDirectory()
        self.addCleanup(workspace.cleanup)
        self.root = Path(workspace.name)
        self.folder = self.root / "target/surefire-reports"
        for folder in ("docs", "src/test/java", self.folder):
            (self.root / folder).mkdir(parents=True)
        (self.root / "docs/requirements.md").write_text(
            (agent.ROOT / "docs/requirements.md").read_text(encoding="utf-8"), encoding="utf-8")
        (self.root / "src/test/java/DomainTest.java").write_text(
            "class DomainTest { @Test void singleUse() {} }", encoding="utf-8")
        self.xml = self.folder / "TEST-DomainTest.xml"
        self.xml.write_text('<testsuite><testcase classname="DomainTest" name="singleUse"/></testsuite>')
        for cls in ("ExampleIntegrationTest", "ExampleE2ETest"):
            (self.root / f"src/test/java/{cls}.java").write_text(
                f"class {cls} {{ @Test void example() {{}} }}", encoding="utf-8")
            (self.folder / f"TEST-{cls}.xml").write_text(
                f'<testsuite><testcase classname="{cls}" name="example"/></testsuite>')
        env = patch.dict(os.environ, {}, clear=True)
        env.start()
        self.addCleanup(env.stop)

    def test_local_summary_appends_and_skips_network(self):
        summary = self.root / "summary"
        summary.write_text("Previous\n")
        os.environ["GITHUB_STEP_SUMMARY"] = str(summary)
        with patch("urllib.request.urlopen") as call:
            self.assertEqual(agent.main(self.root), 0)
            call.assert_not_called()
        report = (self.root / "target/ai-agent-report.md").read_text(encoding="utf-8")
        self.assertIn("API anahtarı yok", report)
        self.assertIn("DomainTest.singleUse (geçti)", report)
        self.assertEqual(summary.read_text(encoding="utf-8"), "Previous\n" + report)

    def test_failure_error_skipped_and_summary(self):
        for path in self.folder.glob("TEST-Example*.xml"):
            path.unlink()
        self.xml.write_text("""<testsuites><testsuite tests="4" failures="1" errors="1" skipped="1">
          <testcase classname="DomainTest" name="singleUse">
            <failure message="expected 403" type="AssertionError">stack
at com.evortak.web.DomainTest.singleUse(DomainTest.java:12)</failure>
          </testcase>
          <testcase classname="XIntegrationTest" name="broken"><error message="token=abc123"/></testcase>
          <testcase classname="XE2ETest" name="skip"><skipped/></testcase>
          <testcase classname="XE2ETest" name="pass"/>
        </testsuite></testsuites>""")
        report, ok = agent.generate(self.root)
        self.assertFalse(ok)
        for text in ("4 test kaydı, 1 başarılı, 2 başarısız, 1 atlandı", "expected 403",
                     "DomainTest.java:12", "CSRF", "XE2ETest.skip"):
            self.assertIn(text, report)
        self.assertNotIn("abc123", report)

    def test_missing_or_corrupt_evidence_fails_closed(self):
        for path in self.folder.glob("*.xml"):
            path.unlink()
        report, ok = agent.generate(self.root)
        self.assertFalse(ok)
        self.assertIn("Test kaydı bulunamadı", report)
        self.xml.write_text("<invalid")
        report, ok = agent.generate(self.root)
        self.assertFalse(ok)
        self.assertIn("okunamadı", report)

    def test_missing_e2e_artifact_is_not_success(self):
        (self.folder / "TEST-ExampleE2ETest.xml").unlink()
        report, ok = agent.generate(self.root)
        self.assertFalse(ok)
        self.assertIn("E2E test raporu eksik", report)
        self.assertIn("ExampleE2ETest.example", report)

    def test_upstream_failure_never_turns_green(self):
        os.environ.update(BUILD_RESULT="failure", E2E_RESULT="skipped")
        report, ok = agent.generate(self.root)
        self.assertFalse(ok)
        self.assertIn("E2E_RESULT = skipped", report)

    def test_api_outage_does_not_fail_good_tests(self):
        os.environ["GEMINI_API_KEY"] = "secret-value"
        with patch("urllib.request.urlopen", side_effect=TimeoutError("secret-value")):
            report, ok = agent.generate(self.root)
        self.assertTrue(ok)
        self.assertIn("yerel analiz", report)
        self.assertNotIn("secret-value", report)

    def test_both_provider_protocols(self):
        for env, body in [
            ("GEMINI_API_KEY", {"candidates": [{"finishReason": "STOP", "content": {"parts": [{"text": "yorum"}]}}]}),
            ("GROQ_API_KEY", {"choices": [{"finish_reason": "stop", "message": {"content": "yorum"}}]}),
        ]:
            with self.subTest(env=env), patch.dict(os.environ, {env: "secret-value"}):
                with patch("urllib.request.urlopen", return_value=io.BytesIO(json.dumps(body).encode())) as call:
                    report, ok = agent.generate(self.root)
                self.assertTrue(ok)
                self.assertIn("yorum", report)
                self.assertNotIn("secret-value", report)
                req = call.call_args.args[0]
                self.assertNotIn("secret-value", req.full_url)
                self.assertIn(b"DomainTest.singleUse", req.data)
                self.assertNotIn("uzunluk sınırı", report)
                payload = json.loads(req.data)
                self.assertNotIn("max_tokens", payload)
                if env == "GEMINI_API_KEY":
                    self.assertEqual(payload["generationConfig"]["maxOutputTokens"], 3500)
                else:
                    self.assertEqual(payload["max_completion_tokens"], 3500)

    def test_length_limit_is_visible_for_both_providers(self):
        for env, body in [
            ("GEMINI_API_KEY", {"candidates": [{"finishReason": "MAX_TOKENS",
                                                "content": {"parts": [{"text": "Kısmi yanıt"}]}}]}),
            ("GROQ_API_KEY", {"choices": [{"finish_reason": "length", "message": {"content": "Kısmi yanıt"}}]}),
        ]:
            with self.subTest(env=env), patch.dict(os.environ, {env: "secret-value"}):
                with patch("urllib.request.urlopen", return_value=io.BytesIO(json.dumps(body).encode())):
                    report, ok = agent.generate(self.root)
                self.assertTrue(ok)
                self.assertIn("uzunluk sınırı nedeniyle kesildi", report)
                self.assertIn("Kısmi yanıt", report)

    def test_empty_truncated_response_preserves_warning_and_fallback(self):
        os.environ["GEMINI_API_KEY"] = "secret-value"
        body = {"candidates": [{"finishReason": "MAX_TOKENS"}]}
        with patch("urllib.request.urlopen", return_value=io.BytesIO(json.dumps(body).encode())):
            report, ok = agent.generate(self.root)
        self.assertTrue(ok)
        self.assertIn("Gemini yanıtı uzunluk sınırı nedeniyle kesildi", report)
        self.assertIn("yerel analiz", report)

    def test_complete_markdown_is_not_cut_at_6000_characters(self):
        os.environ["GROQ_API_KEY"] = "secret-value"
        answer = "## Özet\n" + "Test " * 1250 + "Tamamlandı."
        body = {"choices": [{"finish_reason": "stop", "message": {"content": answer}}]}
        with patch("urllib.request.urlopen", return_value=io.BytesIO(json.dumps(body).encode())):
            report, ok = agent.generate(self.root)
        self.assertTrue(ok)
        self.assertTrue(report.endswith(answer + "\n"))
        self.assertNotIn("<pre>", report)
