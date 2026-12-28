package com.evortak.web;

import java.net.URI;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.*;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;

@Tag("e2e")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FormValidationE2ETest {
    @LocalServerPort int port;
    @Autowired AppUserRepository users;
    @Autowired HouseService houses;
    @Autowired ExpenseService expenses;
    @Autowired PasswordEncoder encoder;
    private ChromeDriver browser;
    private WebDriverWait wait;
    private String email;

    @BeforeEach
    void signIn() {
        email = UUID.randomUUID() + "@ev.test";
        users.save(new AppUser(email, encoder.encode("Test-1234"), "Ece"));
        houses.create(email, "Deneme");
        browser = new ChromeDriver(new ChromeOptions().addArguments(
                "--headless=new", "--no-sandbox", "--disable-dev-shm-usage", "--window-size=1280,900"));
        wait = new WebDriverWait(browser, Duration.ofSeconds(10));
        browser.get("http://127.0.0.1:" + port + "/login");
        element("#username").sendKeys(email);
        element("#password").sendKeys("Test-1234");
        element("form button").click();
        element("#add");
    }

    @AfterEach
    void close() {
        if (browser != null) browser.quit();
    }

    private WebElement element(String selector) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(selector)));
    }

    private void checkError(String path, String message) {
        assertEquals(message, element("main .alert-danger[role='alert']").getText());
        assertEquals(path, URI.create(browser.getCurrentUrl()).getPath());
    }

    @Test
    void yesterdayFailsBothBrowserAndServerValidation() {
        element("nav a[href='/tasks']").click();
        element("input[name='title']").sendKeys("Cam");
        WebElement date = element("input[name='dueDate']");
        LocalDate today = LocalDate.now();
        assertEquals(today.toString(), date.getDomAttribute("min"));
        browser.executeScript("arguments[0].value = arguments[1]", date, today.minusDays(1).toString());
        assertEquals(true, browser.executeScript("return arguments[0].validity.rangeUnderflow", date));
        // Exercise the server check independently of the native date picker.
        browser.executeScript("arguments[0].form.noValidate = true", date);
        element("main form button").click();
        checkError("/tasks", "Görev tarihi bugünden önce olamaz.");
        assertTrue(browser.findElements(By.tagName("article")).isEmpty());
    }

    @Test
    void badShareFromDetailReturnsToLedgerWithOriginalAmount() {
        expenses.save(email, null, "Su", "100", Map.of());
        element("nav a[href='/expenses']").click();
        element("a[href^='/expenses/']").click();
        WebElement amount = element("input[name='totalAmount']");
        amount.clear();
        amount.sendKeys("50");
        WebElement saveButton = element("form[action$='/edit'] button");
        browser.executeScript("arguments[0].scrollIntoView({block: 'center', behavior: 'instant'});", saveButton);
        wait.until(ExpectedConditions.elementToBeClickable(saveButton)).click();
        checkError("/expenses", "Özel payların toplamı gider tutarına eşit olmalı.");
        assertEquals("100.00", element("td.share").getText());
        assertTrue(element("#add-expense").isDisplayed());
    }

    @Test
    void shoppingErrorLeavesAddFormAvailable() {
        element("#name").sendKeys("   ");
        element("#quantity").sendKeys("2");
        element("#add").click();
        checkError("/shopping", "Alanlar 1 ile 100 karakter arasında olmalıdır.");
        assertTrue(element("#add").isEnabled());
    }
}
