package com.makersacademy.acebook.feature;

import com.github.javafaker.Faker;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.ExpectedConditions;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;

@ActiveProfiles("test")
@SpringBootTest()
class UserSearchTest {
    @Autowired
    public UserRepository userRepository;

    private WebDriverWait wait;
    WebDriver driver;
    Faker faker;
    String testUserEmail;
    AuthHelper authHelper;
    User testUser;
    User savedAlice;


    @BeforeEach
    public void setup() {
        userRepository.deleteAll();
        faker = new Faker();
        driver = new ChromeDriver();

        authHelper = new AuthHelper(driver);
        testUserEmail = faker.name().username() + "@email.com";

        testUser = new User(testUserEmail);
        userRepository.save(testUser);

        // Seed test users in PostgreSQL
        User alice = new User();
        alice.setUsername("alice_smith");
        savedAlice = userRepository.save(alice);

        User bob = new User();
        bob.setUsername("bob_builder");
        userRepository.save(bob);

        wait = new WebDriverWait(driver, Duration.ofSeconds(5));
    }

    @AfterEach
    public void tearDown() {
        userRepository.deleteAll();
        driver.close();
    }

    @Test
    void typingFuzzyUsernameShowsDropdownAndNavigatesToProfile() {
        driver.get("http://localhost:8081/posts");
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        WebElement searchInput = driver.findElement(By.name("query"));
        searchInput.click();
        //Typo checks fuzziness in search is working
        searchInput.sendKeys("alce");

        WebElement resultLink = wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        By.cssSelector("#user-search-results a")
                )
        );

        assertTrue(resultLink.getText().contains("alice_smith"));
        assertFalse(driver.findElement(By.id("user-search-results")).getText().contains("bob_builder"));

        // Click the result and verify navigation to /profile/{id}
        resultLink.click();

        wait.until(ExpectedConditions.urlContains("/profile/" + savedAlice.getId()));
        assertTrue(driver.getCurrentUrl().endsWith("/profile/" + savedAlice.getId()));
    }

    @Test
    void typingUnknownUsernameShowsNoUsersFound() {
        driver.get("http://localhost:8081/posts");
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        WebElement searchInput = driver.findElement(By.name("query"));
        searchInput.click();
        searchInput.sendKeys("zzzzz");

        WebElement emptyMessage = wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        By.cssSelector("#user-search-results li")
                )
        );

        assertEquals("No users found", emptyMessage.getText().trim());
    }
}
