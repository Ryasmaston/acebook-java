package com.makersacademy.acebook.feature;

import com.github.javafaker.Faker;
import com.makersacademy.acebook.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ActiveProfiles("test")
@SpringBootTest()
public class ThemeToggleTest {
    @Autowired
    public UserRepository userRepository;

    private WebDriverWait wait;
    WebDriver driver;
    Faker faker;
    String testUserEmail;
    AuthHelper authHelper;

    @BeforeEach
    public void setup() {
        driver = new ChromeDriver();
        faker = new Faker();
        wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        authHelper = new AuthHelper(driver);
        testUserEmail = faker.name().username() + "@email.com";
    }

    @AfterEach
    public void tearDown() {
        userRepository.deleteAll();
        driver.quit();
    }

    // Get the toggle
    private By toggle() {
        return By.id("theme-toggle");
    }

    // Check is dark
    private boolean isDark() {
        String classes = driver.findElement(By.tagName("html")).getDomAttribute("class");
        return classes != null && classes.contains("dark");
    }

    // Always start in light mode
    private void signUpInLightMode() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");
        ((JavascriptExecutor) driver).executeScript(
                "localStorage.setItem('theme','light');");
        driver.navigate().refresh();
        wait.until(ExpectedConditions.visibilityOfElementLocated(toggle()));
        assertFalse(isDark());
    }

    @Test
    public void testToggleButtonIsShownInNavbar() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        wait.until(ExpectedConditions.visibilityOfElementLocated(toggle()));

        assertTrue(driver.findElement(toggle()).isDisplayed());
    }

    @Test
    public void testClickingToggleSwitchesToDarkMode() {
        signUpInLightMode();

        driver.findElement(toggle()).click();

        wait.until(d -> isDark());
        assertEquals("true", driver.findElement(toggle()).getDomAttribute("aria-pressed"));
        assertEquals("Switch to light mode", driver.findElement(toggle()).getDomAttribute("aria-label"));
    }

    @Test
    public void testClickingToggleAgainSwitchesBackToLightMode() {
        signUpInLightMode();

        driver.findElement(toggle()).click();
        wait.until(d -> isDark());

        driver.findElement(toggle()).click();
        wait.until(d -> !isDark());

        assertEquals("false", driver.findElement(toggle()).getDomAttribute("aria-pressed"));
        assertEquals("Switch to dark mode", driver.findElement(toggle()).getDomAttribute("aria-label"));
    }

    @Test
    public void testDarkModeIsRememberedAfterReload() {
        signUpInLightMode();

        driver.findElement(toggle()).click();
        wait.until(d -> isDark());

        driver.navigate().refresh();
        wait.until(ExpectedConditions.visibilityOfElementLocated(toggle()));

        assertTrue(isDark());
    }

    @Test
    public void testDarkModeCarriesToOtherPages() {
        signUpInLightMode();

        driver.findElement(toggle()).click();
        wait.until(d -> isDark());

        driver.get("http://localhost:8081/profile");
        wait.until(ExpectedConditions.visibilityOfElementLocated(toggle()));

        assertTrue(isDark());
    }

    @Test
    public void testLightChoiceIsRememberedAfterReload() {
        signUpInLightMode();

        driver.findElement(toggle()).click();
        wait.until(d -> isDark());
        driver.findElement(toggle()).click();
        wait.until(d -> !isDark());

        driver.navigate().refresh();
        wait.until(ExpectedConditions.visibilityOfElementLocated(toggle()));

        assertFalse(isDark());
    }
}