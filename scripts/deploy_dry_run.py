#!/usr/bin/env python3
"""Start the exact build artifact on loopback, check health, then shut it down."""
import json
import os
import re
import subprocess
import tempfile
import time
import urllib.request
from pathlib import Path


def main():
    jars = list(Path("target").glob("evortak-web-*.jar"))
    if len(jars) != 1:
        raise SystemExit(f"Tek bir çalıştırılabilir JAR bekleniyor. Bulunan: {len(jars)}")
    jar = jars[0]
    print(f"JAR hazır: {jar.name} ({jar.stat().st_size} bayt)", flush=True)
    with tempfile.TemporaryFile() as log:
        process = subprocess.Popen(
            ["java", "-jar", str(jar), "--server.address=127.0.0.1", "--server.port=0"],
            stdout=log, stderr=subprocess.STDOUT)
        try:
            deadline = time.monotonic() + 90
            while time.monotonic() < deadline:
                if process.poll() is not None:
                    raise SystemExit(f"JAR başlatılamadı. Çıkış kodu: {process.returncode}")
                # Read only this process's port. Never accept a different server's response.
                match = re.search(rb"Tomcat started on port (\d+)", os.pread(log.fileno(), 262144, 0))
                if match:
                    url = f"http://127.0.0.1:{int(match[1])}/api/health"
                    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
                    with opener.open(url, timeout=10) as response:
                        if response.geturl() != url or response.status != 200 or json.load(response) != {"status": "UP"}:
                            raise SystemExit("Beklenmeyen /api/health yanıtı.")
                    print("Dry-run başarılı. /api/health HTTP 200, status=UP. Dış ortama yayın yapılmadı.")
                    return
                time.sleep(0.5)
            raise SystemExit("JAR 90 saniye içinde hazır olmadı.")
        finally:
            if process.poll() is None:
                process.terminate()
                try:
                    process.wait(timeout=10)
                except subprocess.TimeoutExpired:
                    process.kill()
                    process.wait()


if __name__ == "__main__":
    main()
