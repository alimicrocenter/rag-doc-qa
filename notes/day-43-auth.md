# Day 43: Spring Security, users table, register and login with BCrypt

**Plan:** a `users` table, one request type for both endpoints, and an `AuthService` that hashes the password on register and checks it on login. Every endpoint stays open today. Day 44 adds the JWT and locks the API.

**How it was checked:** drafted in a scratch copy, and a MockMvc test passed:
- Register gives 201, and the password is saved as a `$2a$10$…` hash that never appears in the response.
- Registering the same email again gives 409. Login ignores upper and lower case in the email.
- A wrong password gives 401, bad input gives 400, and a too-long Arabic password gives 400.
- The CORS preflight from `localhost:5173` still works through Security.

The V5 migration was not run against Postgres in the scratch copy, so step 13 is its first real run.

---

## 1. `backend/pom.xml`: add under the `spring-boot-starter-webmvc` dependency

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
```

## 2. `src/main/resources/db/migration/V5__create_users_table.sql`

```sql
CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
```

`UNIQUE` is the real protection against duplicate accounts. The check in the service is only there to give a friendly error.

## 3. `model/User.java`

```java
package com.ragdocqa.backend.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public User(String email, String passwordHash) {
        this.email = email;
        this.passwordHash = passwordHash;
    }
}
```

## 4. `repository/UserRepository.java`

```java
package com.ragdocqa.backend.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ragdocqa.backend.model.User;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
```

## 5. `dto/AuthRequest.java`

```java
package com.ragdocqa.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Used by both register and login.
public record AuthRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 72) String password) {}
```

## 6. `dto/UserResponse.java`

```java
package com.ragdocqa.backend.dto;

import com.ragdocqa.backend.model.User;

// Never send the password hash back.
public record UserResponse(Long id, String email) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail());
    }
}
```

## 7. `exception/EmailTakenException.java`

```java
package com.ragdocqa.backend.exception;

public class EmailTakenException extends RuntimeException {
    public EmailTakenException(String email) {
        super("An account with " + email + " already exists");
    }
}
```

## 8. `exception/GlobalExceptionHandler.java`: add one import and two handlers above `handleUnexpected`

```java
import org.springframework.security.authentication.BadCredentialsException;
```

```java
    @ExceptionHandler(EmailTakenException.class)
    public ProblemDetail handleEmailTaken(EmailTakenException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ProblemDetail handleBadCredentials(BadCredentialsException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }
```

## 9. `service/AuthService.java`

```java
package com.ragdocqa.backend.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.ragdocqa.backend.dto.AuthRequest;
import com.ragdocqa.backend.dto.UserResponse;
import com.ragdocqa.backend.exception.EmailTakenException;
import com.ragdocqa.backend.model.User;
import com.ragdocqa.backend.repository.UserRepository;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserResponse register(AuthRequest request) {
        // BCrypt allows 72 bytes, and Arabic letters are 2 bytes each
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is too long");
        }
        String email = normalize(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new EmailTakenException(email);
        }
        User user = new User(email, passwordEncoder.encode(request.password()));
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public UserResponse login(AuthRequest request) {
        User user = userRepository.findByEmail(normalize(request.email()))
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("Wrong email or password"));
        return UserResponse.from(user);
    }

    // "Ali@Mail.com" and "ali@mail.com" are the same account
    private static String normalize(String email) {
        return email.toLowerCase(Locale.ROOT);
    }
}
```

Why it is written this way:
- **Same error for both login mistakes:** an unknown email and a wrong password return the same message, so nobody can use login to find out which emails have accounts.
- **The 72-byte check:** `@Size(max = 72)` counts characters, but BCrypt counts bytes. Without the check, a 40-letter Arabic password passes validation and then crashes with a 500.

## 10. `controller/AuthController.java`

```java
package com.ragdocqa.backend.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.ragdocqa.backend.dto.AuthRequest;
import com.ragdocqa.backend.dto.UserResponse;
import com.ragdocqa.backend.service.AuthService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody AuthRequest request) {
        return authService.register(request);
    }

    // Day 44 returns a JWT here.
    @PostMapping("/login")
    public UserResponse login(@Valid @RequestBody AuthRequest request) {
        return authService.login(request);
    }
}
```

## 11. `config/SecurityConfig.java`

```java
package com.ragdocqa.backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())        // the token goes in a header, not a cookie
                .cors(Customizer.withDefaults())     // reuse CorsConfig
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**").permitAll()
                        .anyRequest().permitAll())   // Day 44: authenticated()
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
```

Without `.cors(...)`, Spring Security blocks the browser's preflight request and the React app stops working.

## 12. `application.properties`: add at the end

```properties
# We check passwords ourselves (AuthService), so turn off Boot's default in-memory user
spring.autoconfigure.exclude=org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration
```

Without this line, the app logs a misleading `Using generated security password…` at startup. Type the class name exactly, because a typo stops the app from starting.

---

## 13. Test it (backend running, PowerShell)

```powershell
$h = @{ "Content-Type" = "application/json" }
Invoke-RestMethod -Method Post http://localhost:8080/api/auth/register -Headers $h -Body '{"email":"Ali@Test.com","password":"secret123"}'   # 201 {id, email:"ali@test.com"}
Invoke-RestMethod -Method Post http://localhost:8080/api/auth/register -Headers $h -Body '{"email":"ali@test.com","password":"secret123"}'   # 409 already exists
Invoke-RestMethod -Method Post http://localhost:8080/api/auth/login    -Headers $h -Body '{"email":"ALI@test.com","password":"secret123"}'   # 200
Invoke-RestMethod -Method Post http://localhost:8080/api/auth/login    -Headers $h -Body '{"email":"ali@test.com","password":"wrongpass"}'   # 401
Invoke-RestMethod -Method Post http://localhost:8080/api/auth/register -Headers $h -Body '{"email":"bad","password":"short"}'                # 400
docker exec ragdocqa-db psql -U ragdocqa -c "SELECT id, email, password_hash FROM users;"                                                 # hash starts with $2a$10$
```

Then open the React app and check that documents, upload and streaming chat still work. Everything is still open today, so nothing should change.

**Suggested commit:** `Day 43: users table (V5), register and login with BCrypt, Spring Security config (stateless, CORS, all open until Day 44)`

---

## Notes for Day 44 (leave them out today, they do nothing yet)

These two findings were confirmed by testing against Spring Security 7.1.2. They only matter once `permitAll()` becomes `authenticated()`:

1. **Add `.dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()` as the first rule.** Otherwise streaming chat fails at the end of the stream with "Access Denied, response already committed".
2. **Add `.exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))`.** Otherwise a missing token returns 403 instead of 401, and the Day 46 React app won't know it should send the user to the login page.
