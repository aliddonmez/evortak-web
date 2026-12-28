package com.evortak.web;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.*;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;

@Tag("e2e")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ExpenseTaskE2ETest {
    @LocalServerPort int port;
    @Autowired AppUserRepository users;
    @Autowired HouseService houses;
    @Autowired PasswordEncoder encoder;

    @Test
    void tasksAndSharesSurviveRefresh() {
        String hash = encoder.encode("Test-1234");
        String email = "ali@ev.test";
        users.save(new AppUser(email, hash, "Ali"));
        houses.create(email, "Test Evi");
        for (String name : List.of("Bora", "Can")) {
            AppUser member = new AppUser(name + "@ev.test", hash, name);
            member.join(houses.current(email).getHouse(), Role.MEMBER);
            users.save(member);
        }

        ChromeDriver browser = new ChromeDriver(new ChromeOptions().addArguments(
                "--headless=new", "--no-sandbox", "--disable-dev-shm-usage", "--window-size=1280,900"));
        try {
            browser.manage().timeouts().implicitlyWait(Duration.ofSeconds(5));
            browser.get("http://127.0.0.1:" + port + "/login");
            browser.findElement(By.id("username")).sendKeys(email);
            browser.findElement(By.id("password")).sendKeys("Test-1234");
            browser.findElement(By.cssSelector("form button")).click();
            browser.findElement(By.linkText("Görevler")).click();
            browser.findElement(By.name("title")).sendKeys("Bulaşık");
            browser.findElement(By.cssSelector("main form button")).click();
            browser.findElement(By.cssSelector("form[action$='/complete'] button")).click();
            By completed = By.cssSelector("article form[action$='/undo'] button");
            assertTrue(browser.findElement(completed).isDisplayed());
            browser.navigate().refresh();
            assertTrue(browser.findElement(completed).isDisplayed());
            String task = browser.findElement(By.tagName("article")).getText();
            assertTrue(task.contains("Tamamlayan Ali"), task);
            assertTrue(task.contains("Sıradaki Bora"), task);

            browser.findElement(By.linkText("Giderler")).click();
            browser.findElement(By.id("description")).sendKeys("Su");
            browser.findElement(By.id("total")).sendKeys("100,00");
            browser.findElement(By.id("add-expense")).click();
            checkShares(browser);
            browser.navigate().refresh();
            checkShares(browser);
            browser.findElement(By.linkText("Detay / Düzenle")).click();
            checkShares(browser);
            assertTrue(browser.findElement(By.name("description")).isDisplayed());
            browser.findElement(By.linkText("Bildirimler")).click();
            WebElement notifications = browser.findElement(By.id("notifications"));
            assertTrue(notifications.getText().contains("Bulaşık"));
            assertTrue(notifications.getText().contains("Su · 100.00 TL"));
        } finally {
            browser.quit();
        }
    }

    private void checkShares(WebDriver browser) {
        assertEquals(List.of("33.34", "33.33", "33.33"),
                browser.findElements(By.cssSelector("td.share")).stream().map(WebElement::getText).toList());
    }
}
