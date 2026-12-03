package com.makersacademy.acebook.feature;

import com.github.javafaker.Faker;
import com.makersacademy.acebook.model.Post;
import com.makersacademy.acebook.model.User;
import com.makersacademy.acebook.repository.PostRepository;
import com.makersacademy.acebook.repository.UserRepository;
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


@ActiveProfiles("test")
@SpringBootTest()
public class PostTest {
    @Autowired
    public UserRepository userRepository;

    @Autowired
    public PostRepository postRepository;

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
        postRepository.deleteAll();
        userRepository.deleteAll();
        driver.close();
    }

    @Test
    public void testIndexPageShowsAllPosts() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.id("post-" + testPost.getId())
        ));
        String postText = driver.findElement(By.id("post-" + testPost.getId())).getText();
        assertEquals(postText, testPost.getContent());
    }

    @Test
    public void testUserCanCreateNewPost() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.id("new-post-content")
        ));
        driver.findElement(By.id("new-post-content")).sendKeys("This is a new test post");
        driver.findElement(By.id("submit-new-post")).click();
        long newPostId = testPost.getId() + 1;
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.id("post-" + newPostId)
        ));

        String newPostText = driver.findElement(By.id("post-" + newPostId)).getText();
        assertEquals("This is a new test post", newPostText);
    }

    @Test
    public void testCannotPostIfLoggedInUserDoesNotExist() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.id("new-post-content")
        ));
        postRepository.delete(testPost);
        userRepository.delete(testUser);
        driver.findElement(By.id("new-post-content")).sendKeys("This is a new test post");
        driver.findElement(By.id("submit-new-post")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                        By.id("error-message")
        ));
        String errorMessage = driver.findElement(By.id("error-message")).getText();
        assertEquals("Operation failed - try again later", errorMessage);
    }

    @Test
    public void testUserCanEditPost() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("new-post-content")));
        driver.findElement(By.id("new-post-content")).sendKeys("This is a new test post");
        driver.findElement(By.id("submit-new-post")).click();
        long newPostId = testPost.getId() + 1;
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("post-" + newPostId)));
        wait.until(ExpectedConditions.elementToBeClickable(By.id("post-options-" + newPostId))).click();
        wait.until(ExpectedConditions.elementToBeClickable(By.id("edit-" + newPostId))).click();
        By editInput = By.id("edit-post-content-" + newPostId);
        wait.until(ExpectedConditions.visibilityOfElementLocated(editInput));
        driver.findElement(editInput).clear();
        driver.findElement(editInput).sendKeys("This is a new test post, now edited");
        wait.until(ExpectedConditions.elementToBeClickable(By.id("save-post-" + newPostId))).click();

        wait.until(ExpectedConditions.textToBe(By.id("post-" + newPostId),
                "This is a new test post, now edited"));
        assertEquals("This is a new test post, now edited",
                driver.findElement(By.id("post-" + newPostId)).getText());
    }

    @Test
    public void testUserCanDeletePost() {
        authHelper.signUpTestUser(testUserEmail, "TestPA@ssword");
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.id("new-post-content")
        ));
        driver.findElement(By.id("new-post-content")).sendKeys("This is a new test post");
        driver.findElement(By.id("submit-new-post")).click();
        By newPost = By.xpath("//p[starts-with(@id, 'post-') and contains(., 'This is a new test post')]");
        String newPostId = wait.until(ExpectedConditions.visibilityOfElementLocated(newPost))
                .getDomAttribute("id")
                .replace("post-", "");
        long countBefore = postRepository.count();
        wait.until(ExpectedConditions.elementToBeClickable(
                By.id("post-options-" + newPostId)
        )).click();
        wait.until(ExpectedConditions.elementToBeClickable(
                By.id("delete-post-" + newPostId)
        )).click();
        wait.until(ExpectedConditions.elementToBeClickable(
                By.id("confirm-delete-post-" + newPostId)
        )).click();
        wait.until(ExpectedConditions.invisibilityOfElementLocated(newPost));
        assertEquals(countBefore - 1, postRepository.count());
    }
  
}

