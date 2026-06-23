# Bài tập 4: Quản lý người dùng thư viện - CustomUserDetailsService và PasswordEncoder

## 1. Mục tiêu bài tập

Xây dựng cơ chế xác thực cho hệ thống EduLibrary Corp theo hướng production:

- Không dùng user in-memory.
- Lấy thông tin user từ database.
- Mật khẩu lưu dưới dạng hash.
- Dùng BCryptPasswordEncoder để kiểm tra mật khẩu.
- Hỗ trợ nhiều vai trò cho 1 user (USER, LIBRARIAN, ADMIN).
- Làm rõ luồng Spring Security -> CustomUserDetailsService -> PasswordEncoder.

---

## 2. Phần 1 - Phân tích logic

## 2.1. Vai trò của UserDetailsService

Trong Spring Security, UserDetailsService là nơi cung cấp dữ liệu người dùng cho quá trình đăng nhập.

Khi người dùng gửi username/password:

1. Spring Security nhận request đăng nhập.
2. Gọi loadUserByUsername(username).
3. UserDetailsService truy vấn database để lấy:
- username
- password đã hash
- roles
- trạng thái tài khoản
4. Trả về UserDetails cho Spring Security.

Quan trọng:

- UserDetailsService chỉ tải dữ liệu user.
- Nó không trực tiếp so khớp mật khẩu.

## 2.2. Vai trò của PasswordEncoder

PasswordEncoder đảm nhận 2 việc cốt lõi:

1. Mã hóa mật khẩu khi đăng ký
- Input: mật khẩu gốc.
- Output: chuỗi hash để lưu DB.

2. So khớp mật khẩu khi đăng nhập
- So sánh raw password người dùng nhập với encoded password trong DB qua matches(raw, encoded).

Nhờ đó hệ thống không cần lưu mật khẩu thật.

## 2.3. Vì sao plain text và NoOpPasswordEncoder cực kỳ nguy hiểm

Nếu lưu plain text hoặc dùng NoOpPasswordEncoder:

- DB lộ là lộ toàn bộ mật khẩu thật ngay lập tức.
- Hacker có thể đăng nhập trực tiếp vào hệ thống.
- Người dùng bị rủi ro do tái sử dụng mật khẩu ở email, mạng xã hội, ví điện tử.
- Tăng nguy cơ chiếm quyền tài khoản admin.
- Có thể vi phạm quy định bảo vệ dữ liệu.

Ngay cả khi đã có firewall, VPN, IAM, backup an toàn, rủi ro vẫn tồn tại vì:

- SQL injection
- lỗi code
- lộ backup
- insider threat
- sai cấu hình cloud

Kết luận: plain text và NoOpPasswordEncoder không được dùng trong hệ thống thực tế.

## 2.4. Vì sao BCryptPasswordEncoder được khuyến nghị

BCrypt mạnh vì:

- Hash một chiều: không giải mã ngược.
- Tự sinh salt: cùng mật khẩu vẫn ra hash khác nhau.
- Có cost factor: làm chậm brute-force có chủ đích.
- Tích hợp tự nhiên với Spring Security.

Vì vậy BCryptPasswordEncoder là lựa chọn phổ biến cho web app hiện đại.

---

## 3. Phần 2 - Thực thi

## 3.1. Kiến trúc đề xuất

Thành phần chính:

- Login Request
- SecurityFilterChain
- AuthenticationManager
- DaoAuthenticationProvider
- CustomUserDetailsService
- UserRepository/RoleRepository
- Database (users, roles, user_roles)
- BCryptPasswordEncoder
- SecurityContext

## 3.2. Sơ đồ luồng xác thực

```mermaid
graph TD
    A[User gửi username/password] --> B[SecurityFilterChain]
    B --> C[AuthenticationManager]
    C --> D[DaoAuthenticationProvider]

    D --> E[CustomUserDetailsService]
    E --> F[UserRepository]
    F --> G[(DB: users, roles, user_roles)]

    G --> F
    F --> E
    E --> H[UserDetails: username, password hash, authorities]

    H --> D
    D --> I[BCryptPasswordEncoder.matches]
    I --> J{Password hợp lệ?}

    J -- Không --> K[401 Unauthorized]
    J -- Có --> L[Authentication thành công]
    L --> M[Lưu Authentication vào SecurityContext]
    M --> N[Authorize theo role: USER/LIBRARIAN/ADMIN]
```

---

## 4. Bộ code hoàn chỉnh (Spring Boot 3 + Spring Security 6)

## 4.1. build.gradle

```gradle
plugins {
    id 'java'
    id 'org.springframework.boot' version '3.3.2'
    id 'io.spring.dependency-management' version '1.1.6'
}

group = 'com.example'
version = '0.0.1-SNAPSHOT'

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-web'
    implementation 'org.springframework.boot:spring-boot-starter-security'
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    implementation 'org.springframework.boot:spring-boot-starter-validation'

    runtimeOnly 'com.h2database:h2'

    testImplementation 'org.springframework.boot:spring-boot-starter-test'
    testImplementation 'org.springframework.security:spring-security-test'
}

tasks.named('test') {
    useJUnitPlatform()
}
```

## 4.2. application.properties

```properties
spring.application.name=edulibrary

spring.datasource.url=jdbc:h2:mem:edulibrary;DB_CLOSE_DELAY=-1
spring.datasource.driver-class-name=org.h2.Driver
spring.datasource.username=sa
spring.datasource.password=

spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true
spring.jpa.properties.hibernate.format_sql=true

spring.h2.console.enabled=true
spring.h2.console.path=/h2-console
```

## 4.3. Entity Role

```java
package com.example.edulibrary.entity;

import jakarta.persistence.*;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "roles")
public class Role {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @ManyToMany(mappedBy = "roles")
    private Set<AppUser> users = new HashSet<>();

    public Role() {
    }

    public Role(String name) {
        this.name = name;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Set<AppUser> getUsers() {
        return users;
    }
}
```

## 4.4. Entity AppUser

```java
package com.example.edulibrary.entity;

import jakarta.persistence.*;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "users")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false)
    private boolean enabled = true;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
        name = "user_roles",
        joinColumns = @JoinColumn(name = "user_id"),
        inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    private Set<Role> roles = new HashSet<>();

    public AppUser() {
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public Set<Role> getRoles() {
        return roles;
    }

    public void setRoles(Set<Role> roles) {
        this.roles = roles;
    }
}
```

## 4.5. Repository

UserRepository:

```java
package com.example.edulibrary.repository;

import com.example.edulibrary.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsername(String username);

    boolean existsByUsername(String username);
}
```

RoleRepository:

```java
package com.example.edulibrary.repository;

import com.example.edulibrary.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByName(String name);
}
```

## 4.6. DTO

RegisterRequest:

```java
package com.example.edulibrary.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.Set;

public class RegisterRequest {

    @NotBlank
    private String username;

    @NotBlank
    private String password;

    private Set<String> roles;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Set<String> getRoles() {
        return roles;
    }

    public void setRoles(Set<String> roles) {
        this.roles = roles;
    }
}
```

LoginRequest:

```java
package com.example.edulibrary.dto;

import jakarta.validation.constraints.NotBlank;

public class LoginRequest {

    @NotBlank
    private String username;

    @NotBlank
    private String password;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
```

## 4.7. CustomUserDetailsService

```java
package com.example.edulibrary.service;

import com.example.edulibrary.entity.AppUser;
import com.example.edulibrary.repository.UserRepository;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        AppUser appUser = userRepository.findByUsername(username)
            .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

        Set<GrantedAuthority> authorities = appUser.getRoles().stream()
            .map(role -> new SimpleGrantedAuthority("ROLE_" + role.getName()))
            .collect(Collectors.toSet());

        return User.builder()
            .username(appUser.getUsername())
            .password(appUser.getPassword())
            .disabled(!appUser.isEnabled())
            .authorities(authorities)
            .build();
    }
}
```

## 4.8. SecurityConfiguration

```java
package com.example.edulibrary.configuration;

import com.example.edulibrary.service.CustomUserDetailsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfiguration {

    private final CustomUserDetailsService customUserDetailsService;

    public SecurityConfiguration(CustomUserDetailsService customUserDetailsService) {
        this.customUserDetailsService = customUserDetailsService;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(customUserDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .authenticationProvider(authenticationProvider())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/h2-console/**", "/auth/register", "/auth/login").permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/library/**").hasAnyRole("USER", "LIBRARIAN", "ADMIN")
                .anyRequest().authenticated())
            .httpBasic(Customizer.withDefaults())
            .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()));

        return http.build();
    }
}
```

## 4.9. AuthController

```java
package com.example.edulibrary.controller;

import com.example.edulibrary.dto.LoginRequest;
import com.example.edulibrary.dto.RegisterRequest;
import com.example.edulibrary.entity.AppUser;
import com.example.edulibrary.entity.Role;
import com.example.edulibrary.repository.RoleRepository;
import com.example.edulibrary.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;

    public AuthController(UserRepository userRepository,
                          RoleRepository roleRepository,
                          PasswordEncoder passwordEncoder,
                          AuthenticationManager authenticationManager) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            return ResponseEntity.badRequest().body("Username already exists");
        }

        Set<String> inputRoles = request.getRoles();
        if (inputRoles == null || inputRoles.isEmpty()) {
            inputRoles = Set.of("USER");
        }

        Set<Role> roleEntities = new HashSet<>();
        for (String roleName : inputRoles) {
            Role role = roleRepository.findByName(roleName.toUpperCase())
                .orElseThrow(() -> new IllegalArgumentException("Role not found: " + roleName));
            roleEntities.add(role);
        }

        AppUser user = new AppUser();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setEnabled(true);
        user.setRoles(roleEntities);

        userRepository.save(user);

        return ResponseEntity.ok("Register success for user: " + user.getUsername());
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));

        List<String> authorities = authentication.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .collect(Collectors.toList());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", "Login success");
        response.put("username", authentication.getName());
        response.put("authorities", authorities);

        return ResponseEntity.ok(response);
    }
}
```

## 4.10. LibraryController

```java
package com.example.edulibrary.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LibraryController {

    @GetMapping("/")
    public ResponseEntity<String> home() {
        return ResponseEntity.ok("Welcome to EduLibrary Corp");
    }

    @GetMapping("/library/books")
    public ResponseEntity<String> books() {
        return ResponseEntity.ok("Books endpoint for USER/LIBRARIAN/ADMIN");
    }

    @GetMapping("/library/manage")
    @PreAuthorize("hasAnyRole('LIBRARIAN','ADMIN')")
    public ResponseEntity<String> manageBooks() {
        return ResponseEntity.ok("Manage books endpoint for LIBRARIAN/ADMIN");
    }

    @GetMapping("/admin/users")
    public ResponseEntity<String> manageUsers() {
        return ResponseEntity.ok("Manage users endpoint for ADMIN only");
    }
}
```

## 4.11. DataInitializer (seed roles và user mẫu)

```java
package com.example.edulibrary.configuration;

import com.example.edulibrary.entity.AppUser;
import com.example.edulibrary.entity.Role;
import com.example.edulibrary.repository.RoleRepository;
import com.example.edulibrary.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Set;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initData(RoleRepository roleRepository,
                               UserRepository userRepository,
                               PasswordEncoder passwordEncoder) {
        return args -> {
            Role userRole = roleRepository.findByName("USER")
                .orElseGet(() -> roleRepository.save(new Role("USER")));
            Role librarianRole = roleRepository.findByName("LIBRARIAN")
                .orElseGet(() -> roleRepository.save(new Role("LIBRARIAN")));
            Role adminRole = roleRepository.findByName("ADMIN")
                .orElseGet(() -> roleRepository.save(new Role("ADMIN")));

            if (!userRepository.existsByUsername("user01")) {
                AppUser u = new AppUser();
                u.setUsername("user01");
                u.setPassword(passwordEncoder.encode("password123"));
                u.setEnabled(true);
                u.setRoles(Set.of(userRole));
                userRepository.save(u);
            }

            if (!userRepository.existsByUsername("librarian01")) {
                AppUser l = new AppUser();
                l.setUsername("librarian01");
                l.setPassword(passwordEncoder.encode("password123"));
                l.setEnabled(true);
                l.setRoles(Set.of(userRole, librarianRole));
                userRepository.save(l);
            }

            if (!userRepository.existsByUsername("admin01")) {
                AppUser a = new AppUser();
                a.setUsername("admin01");
                a.setPassword(passwordEncoder.encode("password123"));
                a.setEnabled(true);
                a.setRoles(Set.of(userRole, adminRole));
                userRepository.save(a);
            }
        };
    }
}
```

---

## 5. Cách kiểm tra nhanh

Đăng ký user mới:

```bash
curl -X POST http://localhost:8080/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"newuser","password":"mypassword","roles":["USER"]}'
```

Đăng nhập:

```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin01","password":"password123"}'
```

Test phân quyền:

```bash
curl -u admin01:password123 http://localhost:8080/admin/users
curl -u user01:password123 http://localhost:8080/admin/users
curl -u user01:password123 http://localhost:8080/library/books
```

Kỳ vọng:

- admin01 vào /admin/users: 200
- user01 vào /admin/users: 403
- user01 vào /library/books: 200

---

## 6. Kết luận

Bài làm đã đáp ứng đủ cả 2 phần:

- Phần phân tích: nêu rõ vai trò UserDetailsService, PasswordEncoder, rủi ro plain text/NoOp, lý do dùng BCrypt.
- Phần thực thi: có kiến trúc, sơ đồ luồng, và bộ code Spring Boot đầy đủ để chạy xác thực bằng CustomUserDetailsService + BCryptPasswordEncoder + phân quyền nhiều vai trò.
