package com.evortak.web;

import java.time.Duration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import static org.junit.jupiter.api.Assertions.*;

@Tag("e2e")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ShoppingE2ETest {
    @LocalServerPort int port;
    @Autowired ShoppingItemRepository items;

    @Test
    void purchaseSurvivesRefresh() {
        ChromeOptions options = new ChromeOptions().addArguments(
                "--headless=new", "--no-sandbox", "--disable-dev-shm-usage", "--window-size=1280,900");
        ChromeDriver browser = new ChromeDriver(options);
        try {
            browser.manage().timeouts().implicitlyWait(Duration.ofSeconds(5));
            browser.get("http://127.0.0.1:" + port + "/register");
            browser.findElement(By.id("displayName")).sendKeys("Ada");
            browser.findElement(By.id("email")).sendKeys("ada@example.org");
            browser.findElement(By.id("password")).sendKeys("Test-1234");
            browser.findElement(By.cssSelector("form button")).click();
            browser.findElement(By.id("username")).sendKeys("ada@example.org");
            browser.findElement(By.id("password")).sendKeys("Test-1234");
            browser.findElement(By.cssSelector("form button")).click();
            browser.findElement(By.id("name")).sendKeys("Ada Evi");
            browser.findElement(By.cssSelector("form[action='/house'] button")).click();
            browser.findElement(By.cssSelector("main a[href='/shopping']")).click();
            browser.findElement(By.id("name")).sendKeys("süt");
            browser.findElement(By.id("quantity")).sendKeys("2 litre");
            browser.findElement(By.id("add")).click();
            browser.findElement(By.cssSelector(".purchase")).click();
            By bought = By.cssSelector("article[data-purchased='true'] h2");
            new WebDriverWait(browser, Duration.ofSeconds(10))
                    .until(driver -> driver.findElement(bought).isDisplayed());
            browser.navigate().refresh();
            assertEquals("2 litre süt", browser.findElement(bought).getText());
            ShoppingItem saved = items.findAll().get(0);
            assertTrue(saved.isPurchased());
            assertEquals("2 litre süt", saved.getQuantity() + " " + saved.getName());
        } finally {
            browser.quit();
        }
    }
}
