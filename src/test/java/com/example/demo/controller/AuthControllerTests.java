package com.example.demo.controller;

import com.example.demo.model.User;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.AuthService;
import com.example.demo.service.JwtService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerTests {
    private static final String AUTH_REQUEST = """
        {"name":"Ana","email":"ana@example.com","password":"LocalTest1!"}
        """;
    private static final String LOGIN_REQUEST = """
        {"email":"ana@example.com","password":"LocalTest1!"}
        """;

    @ParameterizedTest
    @CsvSource({"default,false", "prod,true"})
    void sendsJwtOnlyInAnHttpOnlyCookie(String profile, boolean secure) {
        ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withBean(UserRepository.class, InMemoryUserRepository::new)
            .withBean(AuthService.class)
            .withBean(JwtService.class)
            .withBean(AuthController.class);
        if (profile.equals("prod")) {
            contextRunner = contextRunner.withPropertyValues(
                "spring.profiles.active=prod",
                "JWT_SECRET=production-profile-test-signing-key"
            );
        }

        contextRunner.run(context -> {
            MockMvc mvc = MockMvcBuilders.standaloneSetup(context.getBean(AuthController.class)).build();

            mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(AUTH_REQUEST))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").doesNotHaveJsonPath())
                .andExpect(cookie().value("access_token", not(emptyOrNullString())))
                .andExpect(cookie().httpOnly("access_token", true))
                .andExpect(cookie().secure("access_token", secure));

            mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN_REQUEST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").doesNotHaveJsonPath())
                .andExpect(cookie().value("access_token", not(emptyOrNullString())))
                .andExpect(cookie().httpOnly("access_token", true))
                .andExpect(cookie().secure("access_token", secure));

            mvc.perform(post("/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(cookie().maxAge("access_token", 0))
                .andExpect(cookie().httpOnly("access_token", true))
                .andExpect(cookie().secure("access_token", secure));
        });
    }

    private static class InMemoryUserRepository extends UserRepository {
        private User savedUser;

        InMemoryUserRepository() {
            super(null);
        }

        @Override
        public Optional<User> findByEmail(String email) {
            return Optional.ofNullable(savedUser).filter(user -> user.getEmail().equals(email));
        }

        @Override
        public User save(User user) {
            savedUser = user;
            return user;
        }
    }
}
