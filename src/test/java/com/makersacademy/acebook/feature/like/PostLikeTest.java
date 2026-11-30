package com.makersacademy.acebook.feature.like;

import com.github.javafaker.Faker;
import com.makersacademy.acebook.feature.AuthHelper;
import com.makersacademy.acebook.model.Post;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.model.like.PostLike;
import com.makersacademy.acebook.repository.PostRepository;
import com.makersacademy.acebook.repository.UserRepository;
import com.makersacademy.acebook.repository.like.PostLikeRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ActiveProfiles("test")
@SpringBootTest()
public class PostLikeTest {
    @Autowired
    public UserRepository userRepository;

    @Autowired
    public PostRepository postRepository;

    @Autowired
    public PostLikeRepository postLikeRepository;

    private WebDriverWait wait;
    WebDriver driver;
    Faker faker;
    String testUserEmail;
    AuthHelper authHelper;
    Post testPost;
    User testUser;

    @BeforeEach
    public void setup() {
        driver = new ChromeDriver();
        faker = new Faker();
        wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        authHelper = new AuthHelper(driver);
        testUserEmail = faker.name().username() + "@email.com";

        testUser = new User(testUserEmail);
        userRepository.save(testUser);

        testPost = new Post();
        testPost.setUser(testUser);
        testPost.setContent("This is a test post");
        postRepository.save(testPost);
    }

    @AfterEach
    public void tearDown() {
        postLikeRepository.deleteAll();
        postRepository.deleteAll();
        userRepository.deleteAll();
        driver.close();
    }

    @Test
    public void testPostStartsWithNoLikes() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        By likeCount = By.id("like-count-" + testPost.getId());
        wait.until(ExpectedConditions.visibilityOfElementLocated(likeCount));

        assertEquals("0 likes", driver.findElement(likeCount).getText());
    }

    @Test
    public void testUserCanLikePost() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        By likeButton = By.id("like-post-" + testPost.getId());
        By likeCount = By.id("like-count-" + testPost.getId());
        By likeNames = By.id("like-names-" + testPost.getId());

        wait.until(ExpectedConditions.elementToBeClickable(likeButton)).click();
        wait.until(ExpectedConditions.textToBe(likeCount, "1 like"));

        assertTrue(driver.findElement(likeNames).getText().contains(testUserEmail));
        assertEquals(1, postLikeRepository.count());
    }

    @Test
    public void testUserCanUnlikePost() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        By likeButton = By.id("like-post-" + testPost.getId());
        By likeCount = By.id("like-count-" + testPost.getId());

        wait.until(ExpectedConditions.elementToBeClickable(likeButton)).click();
        wait.until(ExpectedConditions.textToBe(likeCount, "1 like"));

        wait.until(ExpectedConditions.elementToBeClickable(likeButton)).click();
        wait.until(ExpectedConditions.textToBe(likeCount, "0 likes"));

        assertEquals(0, postLikeRepository.count());
    }

    @Test
    public void testLikeButtonShowsPressedStateOnlyWhenLiked() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        By likeButton = By.id("like-post-" + testPost.getId());
        By likeCount = By.id("like-count-" + testPost.getId());

        wait.until(ExpectedConditions.elementToBeClickable(likeButton));
        assertEquals("false", driver.findElement(likeButton).getDomAttribute("aria-pressed"));

        driver.findElement(likeButton).click();
        wait.until(ExpectedConditions.textToBe(likeCount, "1 like"));
        assertEquals("true", driver.findElement(likeButton).getDomAttribute("aria-pressed"));
    }

    @Test
    public void testPostShowsLikesFromOtherUsers() {
        User otherUser = new User(faker.name().username() + "@other.com");
        userRepository.save(otherUser);
        postLikeRepository.save(new PostLike(otherUser, testPost));

        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        By likeButton = By.id("like-post-" + testPost.getId());
        By likeCount = By.id("like-count-" + testPost.getId());
        By likeNames = By.id("like-names-" + testPost.getId());

        wait.until(ExpectedConditions.textToBe(likeCount, "1 like"));
        assertTrue(driver.findElement(likeNames).getText().contains(otherUser.getUsername()));
        assertEquals("false", driver.findElement(likeButton).getDomAttribute("aria-pressed"));

        driver.findElement(likeButton).click();
        wait.until(ExpectedConditions.textToBe(likeCount, "2 likes"));
    }
}