package org.drda.passport.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.drda.passport.WebTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class SignInTest extends WebTest {

    @Value("${app.sample-password}")
    private String password;

    @Test
    void theRightPasswordOpensTheDashboard() throws Exception {
        signIn("admin@drda.example", password, "10.0.0.1").andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void anUnknownEmailAndAWrongPasswordLookTheSame() throws Exception {
        signIn("nobody@drda.example", password, "10.0.0.2").andExpect(redirectedUrl("/login?error"));
        signIn("admin@drda.example", "wrong", "10.0.0.2").andExpect(redirectedUrl("/login?error"));
        mvc.perform(get("/login").param("error", ""))
                .andExpect(content().string(containsString("Email or password is incorrect")));
    }

    @Test
    void fiveWrongPasswordsLockTheAccount() throws Exception {
        for (int i = 0; i < 5; i++) {
            signIn("decision@drda.example", "wrong", "10.0.0.3");
        }
        signIn("decision@drda.example", password, "10.0.0.3").andExpect(redirectedUrl("/login?error"));
        assertThat(users.findByEmailIgnoreCase("decision@drda.example").orElseThrow().getLockedUntil()).isNotNull();
    }

    @Test
    void tooManyTriesFromOneComputerAreStopped() throws Exception {
        for (int i = 0; i < 45; i++) {
            signIn("nobody" + i + "@drda.example", "wrong", "10.0.0.4");
        }
        signIn("nobody@drda.example", "wrong", "10.0.0.4").andExpect(status().isTooManyRequests());
    }

    @Test
    void passwordsAreStoredAsHashes() {
        assertThat(users.findAll()).allSatisfy(user -> assertThat(user.getPasswordHash()).startsWith("$2a$12$"));
    }

    private ResultActions signIn(String email, String typed, String address) throws Exception {
        return mvc.perform(post("/login").param("email", email).param("password", typed).with(csrf())
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                }));
    }
}
