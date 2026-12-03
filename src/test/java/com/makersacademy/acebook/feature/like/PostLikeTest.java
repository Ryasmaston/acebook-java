package com.makersacademy.acebook.feature.like;

import com.github.javafaker.Faker;
import com.makersacademy.acebook.feature.AuthHelper;
import com.makersacademy.acebook.model.Post;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.model.like.PostLike;
import com.makersacademy.acebook.model.like.ReactionType;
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

    // some helper methods

    private By trigger() {
        return By.id("react-trigger-" + testPost.getId());
    }

    private By count() {
        return By.id("like-count-" + testPost.getId());
    }

    private By dialog() {
        return By.id("reactors-dialog-" + testPost.getId());
    }

    private void react(ReactionType type) {
        wait.until(ExpectedConditions.elementToBeClickable(trigger())).click();
        By option = By.id("react-" + type.name() + "-" + testPost.getId());
        wait.until(ExpectedConditions.elementToBeClickable(option)).click();
    }

    @Test
    public void testPostStartsWithNoReacts() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        wait.until(ExpectedConditions.visibilityOfElementLocated(count()));

        assertEquals("0 reacts", driver.findElement(count()).getText());
        assertEquals("Like", driver.findElement(trigger()).getText());
    }

    @Test
    public void testUserCanReactToPost() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "1 react"));

        assertEquals(ReactionType.LIKE.getEmoji(), driver.findElement(trigger()).getText());
        assertEquals(1, postLikeRepository.count());
    }

    @Test
    public void testUserCanRemoveReactionByClickingSameEmoji() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "1 react"));

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "0 reacts"));

        assertEquals("Like", driver.findElement(trigger()).getText());
        assertEquals(0, postLikeRepository.count());
    }

    @Test
    public void testUserCanChangeReaction() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "1 react"));

        react(ReactionType.LOVE);
        wait.until(ExpectedConditions.textToBe(trigger(), ReactionType.LOVE.getEmoji()));

        assertEquals("1 react", driver.findElement(count()).getText());
        assertEquals(1, postLikeRepository.count());
        assertEquals(ReactionType.LOVE,
                postLikeRepository.findByUserAndPost(testUser, testPost).get().getReaction());
    }

    @Test
    public void testReactButtonShowsPressedStateOnlyWhenReacted() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        wait.until(ExpectedConditions.visibilityOfElementLocated(trigger()));
        assertEquals("false", driver.findElement(trigger()).getDomAttribute("aria-pressed"));

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "1 react"));
        assertEquals("true", driver.findElement(trigger()).getDomAttribute("aria-pressed"));
    }

    @Test
    public void testPostShowsReactsFromOtherUsers() {
        User otherUser = new User(faker.name().username() + "@other.com");
        userRepository.save(otherUser);
        postLikeRepository.save(new PostLike(otherUser, testPost, ReactionType.LIKE));

        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        wait.until(ExpectedConditions.textToBe(count(), "1 react"));
        assertEquals("Like", driver.findElement(trigger()).getText());

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "2 reacts"));
    }

    @Test
    public void testReactionCountsShowPerEmoji() {
        User otherUser = new User(faker.name().username() + "@other.com");
        userRepository.save(otherUser);
        postLikeRepository.save(new PostLike(otherUser, testPost, ReactionType.LOVE));

        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "2 reacts"));

        By likeSummary = By.id("reaction-count-LIKE-" + testPost.getId());
        By loveSummary = By.id("reaction-count-LOVE-" + testPost.getId());
        assertEquals(ReactionType.LIKE.getEmoji() + " 1", driver.findElement(likeSummary).getText());
        assertEquals(ReactionType.LOVE.getEmoji() + " 1", driver.findElement(loveSummary).getText());
    }

    @Test
    public void testDialogListsWhoReacted() {
        User otherUser = new User(faker.name().username() + "@other.com");
        userRepository.save(otherUser);
        postLikeRepository.save(new PostLike(otherUser, testPost, ReactionType.LOVE));

        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "2 reacts"));

        driver.findElement(count()).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(dialog()));

        String dialogText = driver.findElement(dialog()).getText();
        assertTrue(dialogText.contains(testUserEmail));
        assertTrue(dialogText.contains(otherUser.getUsername()));
        assertTrue(dialogText.contains(ReactionType.LIKE.getEmoji()));
        assertTrue(dialogText.contains(ReactionType.LOVE.getEmoji()));
    }

    @Test
    public void testUserWithCustomUsernameCanReact() {
        testUser.setUsername("custom_" + faker.number().digits(6));
        userRepository.save(testUser);

        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "1 react"));

        assertEquals(ReactionType.LIKE.getEmoji(), driver.findElement(trigger()).getText());
        assertEquals("true", driver.findElement(trigger()).getDomAttribute("aria-pressed"));
    }
}
