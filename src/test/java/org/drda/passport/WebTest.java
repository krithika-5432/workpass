package org.drda.passport;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import org.drda.passport.user.AppUser;
import org.drda.passport.user.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Starts the whole website once, with the sample data and a temporary MySQL in
 * Docker. All web tests share it, so they start only one database.
 */
@SpringBootTest(properties = "app.upload-dir=target/test-uploads")
@AutoConfigureMockMvc
@ActiveProfiles("demo")
public abstract class WebTest {

    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.0");

    static {
        MYSQL.start();
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected UserRepository users;

    /** Signs in as a sample user, for example "engineer1". */
    protected RequestPostProcessor as(String name) {
        return user(appUser(name));
    }

    protected AppUser appUser(String name) {
        return AppUser.of(users.findByEmailIgnoreCase(name + "@drda.example").orElseThrow());
    }
}
