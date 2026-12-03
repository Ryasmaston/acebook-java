package com.makersacademy.acebook.feature.like;

import com.github.javafaker.Faker;
import com.makersacademy.acebook.feature.AuthHelper;
import com.makersacademy.acebook.model.Comment;
import com.makersacademy.acebook.model.Post;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.model.like.CommentLike;
import com.makersacademy.acebook.model.like.ReactionType;
import com.makersacademy.acebook.repository.CommentRepository;
import com.makersacademy.acebook.repository.PostRepository;
import com.makersacademy.acebook.repository.UserRepository;
import com.makersacademy.acebook.repository.like.CommentLikeRepository;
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
public class CommentLikeTest {
    @Autowired
    public UserRepository userRepository;

    @Autowired
    public PostRepository postRepository;

    @Autowired
    public CommentRepository commentRepository;

    @Autowired
    public CommentLikeRepository commentLikeRepository;

    private WebDriverWait wait;
    WebDriver driver;
    Faker faker;
    String testUserEmail;
    AuthHelper authHelper;
    Post testPost;
    User testUser;
    Comment testComment;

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

        testComment = new Comment("This is a test comment");
        testComment.setUser(testUser);
        testComment.setPost(testPost);
        commentRepository.save(testComment);
    }

    @AfterEach
    public void tearDown() {
        commentLikeRepository.deleteAll();
        commentRepository.deleteAll();
        postRepository.deleteAll();
        userRepository.deleteAll();
        driver.close();
    }

    private By trigger() {
        return By.id("comment-react-trigger-" + testComment.getId());
    }

    private By count() {
        return By.id("comment-like-count-" + testComment.getId());
    }

    private By dialog() {
        return By.id("comment-reactors-dialog-" + testComment.getId());
    }

    private void openComments() {
        By toggle = By.cssSelector("[data-collapse-target='comments-collapse-" + testPost.getId() + "']");
        wait.until(ExpectedConditions.elementToBeClickable(toggle)).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.id("comment-like-count-" + testComment.getId())));
    }

    private void react(ReactionType type) {
        wait.until(ExpectedConditions.elementToBeClickable(trigger())).click();
        By option = By.id("comment-react-" + type.name() + "-" + testComment.getId());
        wait.until(ExpectedConditions.elementToBeClickable(option)).click();
    }

    @Test
    public void testCommentStartsWithNoReacts() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        openComments();

        wait.until(ExpectedConditions.visibilityOfElementLocated(count()));

        assertEquals("0 reacts", driver.findElement(count()).getText());
        assertEquals("Like", driver.findElement(trigger()).getText());
    }

    @Test
    public void testUserCanReactToComment() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        openComments();

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "1 react"));

        assertEquals(ReactionType.LIKE.getEmoji(), driver.findElement(trigger()).getText());
        assertEquals(1, commentLikeRepository.count());
    }

    @Test
    public void testUserCanRemoveReactionByClickingSameEmoji() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        openComments();

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "1 react"));

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "0 reacts"));

        assertEquals("Like", driver.findElement(trigger()).getText());
        assertEquals(0, commentLikeRepository.count());
    }

    @Test
    public void testUserCanChangeReaction() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        openComments();

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "1 react"));

        react(ReactionType.LOVE);
        wait.until(ExpectedConditions.textToBe(trigger(), ReactionType.LOVE.getEmoji()));

        assertEquals("1 react", driver.findElement(count()).getText());
        assertEquals(1, commentLikeRepository.count());
        assertEquals(ReactionType.LOVE,
                commentLikeRepository.findByUserAndComment(testUser, testComment).get().getReaction());
    }

    @Test
    public void testReactButtonShowsPressedStateOnlyWhenReacted() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        openComments();

        wait.until(ExpectedConditions.visibilityOfElementLocated(trigger()));
        assertEquals("false", driver.findElement(trigger()).getDomAttribute("aria-pressed"));

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "1 react"));
        assertEquals("true", driver.findElement(trigger()).getDomAttribute("aria-pressed"));
    }

    @Test
    public void testCommentShowsReactsFromOtherUsers() {
        User otherUser = new User(faker.name().username() + "@other.com");
        userRepository.save(otherUser);
        commentLikeRepository.save(new CommentLike(otherUser, testComment, ReactionType.LIKE));

        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        openComments();

        wait.until(ExpectedConditions.textToBe(count(), "1 react"));
        assertEquals("Like", driver.findElement(trigger()).getText());

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "2 reacts"));
    }

    @Test
    public void testReactionCountsShowPerEmoji() {
        User otherUser = new User(faker.name().username() + "@other.com");
        userRepository.save(otherUser);
        commentLikeRepository.save(new CommentLike(otherUser, testComment, ReactionType.LOVE));

        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        openComments();

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "2 reacts"));

        By likeSummary = By.id("comment-reaction-count-LIKE-" + testComment.getId());
        By loveSummary = By.id("comment-reaction-count-LOVE-" + testComment.getId());
        assertEquals(ReactionType.LIKE.getEmoji() + " 1", driver.findElement(likeSummary).getText());
        assertEquals(ReactionType.LOVE.getEmoji() + " 1", driver.findElement(loveSummary).getText());
    }

    @Test
    public void testDialogListsWhoReacted() {
        User otherUser = new User(faker.name().username() + "@other.com");
        userRepository.save(otherUser);
        commentLikeRepository.save(new CommentLike(otherUser, testComment, ReactionType.LOVE));

        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        openComments();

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
    public void testDeletingCommentRemovesItsReactions() {
        commentLikeRepository.save(new CommentLike(testUser, testComment, ReactionType.LIKE));
        assertEquals(1, commentLikeRepository.count());

        commentRepository.delete(testComment);

        assertEquals(0, commentLikeRepository.count());
    }

    @Test
    public void testUserWithCustomUsernameCanReact() {
        testUser.setUsername("custom_" + faker.number().digits(6));
        userRepository.save(testUser);

        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");

        openComments();

        react(ReactionType.LIKE);
        wait.until(ExpectedConditions.textToBe(count(), "1 react"));

        assertEquals(ReactionType.LIKE.getEmoji(), driver.findElement(trigger()).getText());
        assertEquals("true", driver.findElement(trigger()).getDomAttribute("aria-pressed"));
    }
}
