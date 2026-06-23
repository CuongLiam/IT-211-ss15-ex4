# Bài tập 4: Quản lý người dùng thư viện - Xây dựng CustomUserDetailsService và PasswordEncoder

## 1. Mục tiêu bài tập

Bài tập yêu cầu phân tích và đề xuất giải pháp xác thực người dùng cho hệ thống quản lý thư viện số EduLibrary Corp.

Yêu cầu chính:

* Không dùng tài khoản cứng trong bộ nhớ.
* Lấy thông tin người dùng trực tiếp từ database.
* Mật khẩu trong database phải được lưu dưới dạng mã hóa.
* Sử dụng `BCryptPasswordEncoder` để kiểm tra mật khẩu.
* Hỗ trợ nhiều vai trò cho một người dùng như `USER`, `LIBRARIAN`, `ADMIN`.
* Xây dựng luồng xác thực thông qua `CustomUserDetailsService`.

---

## 2. Phần 1 - Phân tích logic

## 2.1. Vai trò của UserDetailsService trong Spring Security

`UserDetailsService` là thành phần chịu trách nhiệm tìm kiếm thông tin người dùng trong quá trình đăng nhập.

Khi người dùng gửi username và password để đăng nhập, Spring Security không tự biết phải lấy thông tin người dùng ở đâu. Vì vậy, nó gọi đến phương thức:

```java
loadUserByUsername(String username)
```

Phương thức này có nhiệm vụ:

* Nhận username từ request đăng nhập.
* Tìm user tương ứng trong database.
* Lấy thông tin username, password đã hash và danh sách roles.
* Chuyển dữ liệu user trong database thành đối tượng `UserDetails`.
* Trả `UserDetails` về cho Spring Security kiểm tra tiếp.

Ví dụ luồng xử lý:

```text
Người dùng nhập username/password
        ↓
Spring Security nhận request đăng nhập
        ↓
Gọi CustomUserDetailsService
        ↓
Tìm user trong database theo username
        ↓
Trả về UserDetails chứa username, password hash, roles
```

Kết luận:

`UserDetailsService` không trực tiếp kiểm tra mật khẩu. Nó chỉ có nhiệm vụ tải thông tin người dùng từ nguồn dữ liệu, thường là database.

---

## 2.2. Vai trò của CustomUserDetailsService

`CustomUserDetailsService` là class tự xây dựng để thay thế cơ chế user in-memory mặc định.

Thay vì khai báo tài khoản cứng như:

```java
User.withUsername("admin")
    .password("password")
    .roles("ADMIN")
    .build();
```

ta xây dựng class riêng:

```java
@Service
public class CustomUserDetailsService implements UserDetailsService {
    // load user from database
}
```

Lợi ích:

* Quản lý user động trong database.
* Có thể thêm, sửa, xóa user mà không cần sửa code.
* Có thể khóa tài khoản, đổi mật khẩu, đổi vai trò.
* Hỗ trợ nhiều role cho mỗi user.
* Phù hợp với hệ thống thực tế.

Ví dụ:

Một user trong database có thể có nhiều vai trò:

```text
username: librarian01
roles: USER, LIBRARIAN
```

Khi đăng nhập, hệ thống sẽ nạp tất cả roles này vào Spring Security để phục vụ phân quyền.

---

## 2.3. Vai trò của PasswordEncoder trong Spring Security

`PasswordEncoder` là thành phần chịu trách nhiệm mã hóa và kiểm tra mật khẩu.

Trong Spring Security, `PasswordEncoder` thường có 2 nhiệm vụ chính:

### Nhiệm vụ 1: Mã hóa mật khẩu khi đăng ký

Khi người dùng tạo tài khoản, hệ thống không lưu mật khẩu gốc.

Ví dụ người dùng nhập:

```text
password123
```

Hệ thống sẽ mã hóa thành chuỗi hash dạng BCrypt:

```text
$2a$10$wQXg9l5Jx7m2v9QF8xYjA.8nYd0lJrP8N6M5p3Q8tZqLxA1B2C3D4
```

Sau đó database chỉ lưu chuỗi hash này.

---

### Nhiệm vụ 2: Kiểm tra mật khẩu khi đăng nhập

Khi người dùng đăng nhập, Spring Security không giải mã mật khẩu trong database.

Thay vào đó, nó dùng:

```java
passwordEncoder.matches(rawPassword, encodedPassword)
```

Trong đó:

* `rawPassword`: mật khẩu người dùng vừa nhập.
* `encodedPassword`: mật khẩu đã hash lấy từ database.

Nếu khớp, đăng nhập thành công.

Nếu không khớp, đăng nhập thất bại.

Kết luận:

`PasswordEncoder` giúp hệ thống không cần lưu mật khẩu thật, từ đó giảm rủi ro khi database bị lộ.

---

## 3. Vì sao lưu mật khẩu plain text là cực kỳ nguy hiểm?

Plain text nghĩa là lưu mật khẩu nguyên bản trong database.

Ví dụ:

```text
username: admin
password: password123
```

Đây là cách làm cực kỳ nguy hiểm.

Nếu database bị lộ, hacker sẽ thấy ngay toàn bộ mật khẩu thật của người dùng.

Hậu quả:

* Hacker đăng nhập trực tiếp vào hệ thống.
* Hacker thử dùng cùng mật khẩu đó ở email, ngân hàng, mạng xã hội.
* Người dùng bị mất nhiều tài khoản khác nếu dùng lại mật khẩu.
* Doanh nghiệp mất uy tín và có thể vi phạm quy định bảo vệ dữ liệu.
* Admin hoặc tài khoản quyền cao có thể bị chiếm quyền hoàn toàn.

Điểm quan trọng:

Dù database có firewall, VPN, phân quyền hay backup an toàn, vẫn không được lưu plain text. Không có hệ thống nào an toàn tuyệt đối. Rủi ro có thể đến từ:

* Lỗi lập trình.
* SQL Injection.
* Nhân viên nội bộ lạm quyền.
* Server bị chiếm quyền.
* Backup database bị lộ.
* Log vô tình ghi mật khẩu.
* Cấu hình cloud sai.

Kết luận mạnh:

Lưu mật khẩu plain text là sai về mặt bảo mật và không nên xuất hiện trong ứng dụng thực tế.

---

## 4. Vì sao NoOpPasswordEncoder nguy hiểm?

`NoOpPasswordEncoder` là encoder không mã hóa mật khẩu.

Nó gần như xử lý mật khẩu theo kiểu plain text.

Ví dụ:

```java
.passwordEncoder(NoOpPasswordEncoder.getInstance())
```

Nếu dùng `NoOpPasswordEncoder`, mật khẩu trong database có thể được lưu trực tiếp như:

```text
123456
password
admin123
```

Vấn đề:

* Không có mã hóa.
* Không có hash.
* Không có salt.
* Không có khả năng chống brute-force tốt.
* Nếu database bị lộ, mật khẩu bị lộ ngay lập tức.

`NoOpPasswordEncoder` chỉ nên dùng trong demo rất nhỏ hoặc ví dụ học tập ban đầu. Không nên dùng trong hệ thống thật.

Kết luận:

`NoOpPasswordEncoder` không phù hợp với ứng dụng production vì nó không bảo vệ mật khẩu người dùng.

---

## 5. Vì sao BCryptPasswordEncoder được khuyến nghị?

`BCryptPasswordEncoder` là lựa chọn phổ biến trong các ứng dụng web hiện đại vì nó được thiết kế riêng cho việc bảo vệ mật khẩu.

BCrypt có các ưu điểm sau:

### 5.1. BCrypt là thuật toán hash một chiều

Mật khẩu sau khi hash không thể giải mã ngược lại thành mật khẩu gốc.

Ví dụ:

```text
password123
```

sau khi hash có thể thành:

```text
$2a$10$Qh6uRzZzUZ2Jtb7Dn/qYtOk8cF.E9Smx7a1UZKHY9xB4VdEjkQZ9y
```

Hệ thống chỉ so sánh bằng `matches()`, không giải mã.

---

### 5.2. BCrypt tự động tạo salt

Salt là dữ liệu ngẫu nhiên được thêm vào quá trình hash mật khẩu.

Nhờ salt, cùng một mật khẩu nhưng mỗi lần hash có thể tạo ra kết quả khác nhau.

Ví dụ cùng là:

```text
password123
```

nhưng BCrypt có thể tạo ra các hash khác nhau:

```text
$2a$10$abc...
$2a$10$xyz...
```

Điều này giúp chống lại rainbow table attack.

---

### 5.3. BCrypt có cơ chế làm chậm có chủ đích

BCrypt cho phép cấu hình độ mạnh thông qua cost factor.

Ví dụ:

```java
new BCryptPasswordEncoder(10)
```

Cost càng cao thì việc hash càng chậm.

Việc này giúp làm giảm hiệu quả của brute-force attack, vì hacker không thể thử hàng triệu mật khẩu mỗi giây một cách dễ dàng.

---

### 5.4. BCrypt phù hợp với Spring Security

Spring Security hỗ trợ rất tốt `BCryptPasswordEncoder`.

Chỉ cần khai báo bean:

```java
@Bean
public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}
```

Sau đó Spring Security có thể tự dùng encoder này để kiểm tra mật khẩu khi đăng nhập.

Kết luận:

`BCryptPasswordEncoder` được khuyến nghị vì an toàn hơn plain text, có salt tự động, chống brute-force tốt hơn và tích hợp trực tiếp với Spring Security.

---

## 6. Phần 2 - Đề xuất kiến trúc giải pháp

## 6.1. Các thành phần chính

Hệ thống xác thực nên gồm các thành phần sau:

### 1. Login Request

Người dùng gửi username và password từ form đăng nhập hoặc API đăng nhập.

Ví dụ:

```json
{
  "username": "admin",
  "password": "password123"
}
```

---

### 2. Spring Security Filter Chain

Là lớp lọc bảo mật đứng trước Controller.

Nhiệm vụ:

* Chặn request đăng nhập.
* Chuyển thông tin username/password cho AuthenticationManager.
* Chặn request chưa xác thực.
* Kiểm tra quyền truy cập sau khi đăng nhập.

---

### 3. AuthenticationManager

Là thành phần điều phối quá trình xác thực.

Nó nhận username/password từ Spring Security Filter Chain, sau đó giao cho `AuthenticationProvider` xử lý.

---

### 4. AuthenticationProvider

Thành phần thực hiện xác thực thực tế.

Nó thường dùng:

* `UserDetailsService` để lấy user từ database.
* `PasswordEncoder` để so sánh mật khẩu người dùng nhập với mật khẩu hash trong database.

---

### 5. CustomUserDetailsService

Class tự xây dựng để lấy user từ database.

Nhiệm vụ:

* Tìm user theo username.
* Nếu không tìm thấy thì ném lỗi.
* Nếu tìm thấy thì lấy username, password hash, roles.
* Chuyển entity user thành `UserDetails`.

---

### 6. UserRepository

Interface giao tiếp với database.

Ví dụ:

```java
Optional<User> findByUsername(String username);
```

---

### 7. Database

Lưu bảng users và roles.

Ví dụ bảng `users`:

```text
id | username | password_hash | enabled
1  | admin    | $2a$10$...    | true
```

Ví dụ bảng `roles`:

```text
id | role_name
1  | USER
2  | LIBRARIAN
3  | ADMIN
```

Ví dụ bảng `user_roles`:

```text
user_id | role_id
1       | 1
1       | 3
```

---

### 8. PasswordEncoder

Dùng để kiểm tra mật khẩu.

Nó so sánh:

```text
Mật khẩu người dùng nhập
        với
Mật khẩu hash trong database
```

Nếu khớp, xác thực thành công.

---

## 6.2. Sơ đồ luồng xác thực dạng Mermaid

```mermaid
graph TD
    A[Người dùng gửi username và password] --> B[Spring Security Filter Chain]

    B --> C[AuthenticationManager]
    C --> D[AuthenticationProvider]

    D --> E[CustomUserDetailsService]
    E --> F[UserRepository]
    F --> G[(Database users / roles)]

    G --> F
    F --> E
    E --> H[Trả về UserDetails gồm username, password hash, roles]

    H --> D
    D --> I[PasswordEncoder BCrypt]

    I --> J{Mật khẩu có khớp không?}

    J -- Không khớp --> K[Đăng nhập thất bại]
    J -- Khớp --> L[Xác thực thành công]

    L --> M[Tạo Authentication object]
    M --> N[Lưu vào SecurityContext]
    N --> O[Cho phép truy cập tài nguyên theo quyền]
```

---

## 6.3. Giải thích sơ đồ

### Bước 1: Người dùng gửi thông tin đăng nhập

Người dùng nhập:

```text
username
password
```

Sau đó gửi request đăng nhập đến hệ thống.

---

### Bước 2: Spring Security Filter Chain chặn request

Request không đi thẳng vào Controller.

Nó đi qua `Spring Security Filter Chain` trước.

Filter Chain nhận thông tin đăng nhập và chuyển cho `AuthenticationManager`.

---

### Bước 3: AuthenticationManager điều phối xác thực

`AuthenticationManager` không tự truy vấn database.

Nó chuyển việc xác thực cho `AuthenticationProvider`.

---

### Bước 4: AuthenticationProvider gọi CustomUserDetailsService

`AuthenticationProvider` gọi:

```java
loadUserByUsername(username)
```

trong `CustomUserDetailsService`.

---

### Bước 5: CustomUserDetailsService truy vấn database

`CustomUserDetailsService` gọi `UserRepository`:

```java
findByUsername(username)
```

Nếu không tìm thấy user:

```java
throw new UsernameNotFoundException("User not found");
```

Nếu tìm thấy user, hệ thống lấy:

* username
* password hash
* roles
* trạng thái tài khoản

Sau đó chuyển thành `UserDetails`.

---

### Bước 6: PasswordEncoder kiểm tra mật khẩu

Spring Security dùng `BCryptPasswordEncoder` để kiểm tra:

```java
passwordEncoder.matches(rawPassword, encodedPassword)
```

Trong đó:

* `rawPassword`: mật khẩu người dùng nhập.
* `encodedPassword`: mật khẩu hash trong database.

Nếu không khớp, đăng nhập thất bại.

Nếu khớp, đăng nhập thành công.

---

### Bước 7: Lưu Authentication vào SecurityContext

Khi xác thực thành công, Spring Security tạo đối tượng `Authentication`.

Đối tượng này chứa:

* username
* roles
* trạng thái authenticated

Sau đó lưu vào `SecurityContext`.

Từ thời điểm này, hệ thống biết người dùng hiện tại là ai và có quyền gì.

---

### Bước 8: Phân quyền truy cập tài nguyên

Sau khi đăng nhập thành công, khi người dùng truy cập tài nguyên, Spring Security kiểm tra quyền.

Ví dụ:

```java
.requestMatchers("/admin/**").hasRole("ADMIN")
.requestMatchers("/library/**").hasAnyRole("USER", "LIBRARIAN", "ADMIN")
```

Nếu user có quyền phù hợp, request được xử lý.

Nếu không có quyền, hệ thống trả về lỗi:

```text
403 Forbidden
```

---

## 7. Phần 2 - Thực thi

## 7.1. Cấu trúc thư mục dự án

```text
src/main/java/com/example/edulibrary/
├── EduLibraryApplication.java
├── configuration/
│   └── SecurityConfiguration.java
├── controller/
│   └── AuthController.java
├── dto/
│   ├── UserLoginDto.java
│   └── UserRegisterDto.java
├── entity/
│   ├── Role.java
│   ├── User.java
│   └── UserRole.java
├── repository/
│   ├── RoleRepository.java
│   └── UserRepository.java
└── service/
    └── CustomUserDetailsService.java

src/main/resources/
├── application.properties
└── data.sql
```

---

## 7.2. Dependency trong `build.gradle`

```gradle
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-web'
    implementation 'org.springframework.boot:spring-boot-starter-security'
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    runtimeOnly 'com.h2database:h2'

    testImplementation 'org.springframework.boot:spring-boot-starter-test'
    testImplementation 'org.springframework.security:spring-security-test'
}
```

---

## 7.3. Cấu hình `application.properties`

```properties
spring.datasource.url=jdbc:h2:mem:edulibrary
spring.datasource.driver-class-name=org.h2.Driver
spring.datasource.username=sa
spring.datasource.password=

spring.jpa.database-platform=org.hibernate.dialect.H2Dialect
spring.jpa.hibernate.ddl-auto=create-drop
spring.sql.init.mode=always

spring.h2.console.enabled=true
spring.h2.console.path=/h2-console
```

---

## 7.4. Entity `Role.java`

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
    private Set<User> users = new HashSet<>();

    public Role() {}

    public Role(String name) {
        this.name = name;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Set<User> getUsers() { return users; }
}
```

---

## 7.5. Entity `User.java`

```java
package com.example.edulibrary.entity;

import jakarta.persistence.*;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "users")
public class User {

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

    public User() {}

    public Long getId() { return id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public Set<Role> getRoles() { return roles; }
    public void setRoles(Set<Role> roles) { this.roles = roles; }
}
```

---

## 7.6. Repository `UserRepository.java`

```java
package com.example.edulibrary.repository;

import com.example.edulibrary.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);
}
```

---

## 7.7. Repository `RoleRepository.java`

```java
package com.example.edulibrary.repository;

import com.example.edulibrary.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByName(String name);
}
```

---

## 7.8. DTO `UserRegisterDto.java`

```java
package com.example.edulibrary.dto;

import java.util.Set;

public class UserRegisterDto {

    private String username;
    private String password;
    private Set<String> roles;

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public Set<String> getRoles() { return roles; }
    public void setRoles(Set<String> roles) { this.roles = roles; }
}
```

---

## 7.9. DTO `UserLoginDto.java`

```java
package com.example.edulibrary.dto;

public class UserLoginDto {

    private String username;
    private String password;

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
```

---

## 7.10. `CustomUserDetailsService.java`

Đây là thành phần trung tâm: lấy thông tin user từ database và chuyển thành `UserDetails` mà Spring Security hiểu được.

```java
package com.example.edulibrary.service;

import com.example.edulibrary.entity.Role;
import com.example.edulibrary.entity.User;
import com.example.edulibrary.repository.UserRepository;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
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
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {

        // Tìm user trong database theo username
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "Không tìm thấy người dùng: " + username));

        // Chuyển Set<Role> thành Set<GrantedAuthority>
        // Spring Security cần GrantedAuthority để phân quyền
        Set<GrantedAuthority> authorities = user.getRoles()
                .stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role.getName()))
                .collect(Collectors.toSet());

        // Trả về đối tượng UserDetails chuẩn của Spring Security
        // Spring Security sẽ dùng password này để so sánh với BCrypt
        return new org.springframework.security.core.userdetails.User(
                user.getUsername(),
                user.getPassword(),   // password đã được hash BCrypt trong database
                user.isEnabled(),     // tài khoản có được kích hoạt không
                true,                 // accountNonExpired
                true,                 // credentialsNonExpired
                true,                 // accountNonLocked
                authorities
        );
    }
}
```

Giải thích:

* `findByUsername(username)`: truy vấn database, ném lỗi nếu không tìm thấy.
* `SimpleGrantedAuthority("ROLE_" + role.getName())`: Spring Security yêu cầu prefix `ROLE_` khi dùng `hasRole()`.
* `user.getPassword()`: trả về mật khẩu đã hash BCrypt — Spring Security tự gọi `BCryptPasswordEncoder.matches()` để kiểm tra.
* `user.isEnabled()`: cho phép khóa tài khoản mà không cần xóa khỏi database.

---

## 7.11. `SecurityConfiguration.java`

Cấu hình này kết nối `CustomUserDetailsService` và `BCryptPasswordEncoder` vào Spring Security.

```java
package com.example.edulibrary.configuration;

import com.example.edulibrary.service.CustomUserDetailsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfiguration {

    private final CustomUserDetailsService customUserDetailsService;

    public SecurityConfiguration(CustomUserDetailsService customUserDetailsService) {
        this.customUserDetailsService = customUserDetailsService;
    }

    // Bean BCryptPasswordEncoder — dùng để mã hóa và kiểm tra mật khẩu
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // DaoAuthenticationProvider kết nối CustomUserDetailsService + PasswordEncoder
    // Đây là nơi Spring Security biết phải lấy user từ đâu và encode như thế nào
    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(customUserDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    // AuthenticationManager cho phép inject vào AuthController để xác thực thủ công
    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    // Cấu hình SecurityFilterChain — phân quyền các endpoint
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .authenticationProvider(authenticationProvider())
            .authorizeHttpRequests(authorize -> authorize
                .requestMatchers("/h2-console/**").permitAll()
                .requestMatchers("/auth/register", "/auth/login").permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/library/**").hasAnyRole("USER", "LIBRARIAN", "ADMIN")
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginProcessingUrl("/auth/login-form")
                .permitAll()
            )
            .logout(logout -> logout.permitAll())
            .csrf(csrf -> csrf
                .ignoringRequestMatchers("/auth/**", "/h2-console/**")
            )
            .headers(headers -> headers
                .frameOptions(frame -> frame.sameOrigin()) // cho H2 console
            );

        return http.build();
    }
}
```

Giải thích:

* `DaoAuthenticationProvider`: nối `CustomUserDetailsService` với `BCryptPasswordEncoder`, Spring Security sẽ tự gọi `loadUserByUsername()` rồi dùng encoder để so sánh mật khẩu.
* `/auth/register` và `/auth/login`: public để người dùng chưa đăng nhập có thể đăng ký và đăng nhập.
* `/admin/**`: chỉ `ADMIN` được truy cập.
* `/library/**`: cả `USER`, `LIBRARIAN`, `ADMIN` đều được truy cập.

---

## 7.12. `AuthController.java`

Controller xử lý đăng ký (mã hóa mật khẩu trước khi lưu) và đăng nhập (xác thực qua `AuthenticationManager`).

```java
package com.example.edulibrary.controller;

import com.example.edulibrary.dto.UserLoginDto;
import com.example.edulibrary.dto.UserRegisterDto;
import com.example.edulibrary.entity.Role;
import com.example.edulibrary.entity.User;
import com.example.edulibrary.repository.RoleRepository;
import com.example.edulibrary.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.HashSet;
import java.util.Set;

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

    // POST /auth/register
    // Đăng ký tài khoản mới, mã hóa mật khẩu trước khi lưu database
    @PostMapping("/register")
    public ResponseEntity<String> register(@RequestBody UserRegisterDto dto) {

        if (userRepository.existsByUsername(dto.getUsername())) {
            return ResponseEntity.badRequest().body("Username đã tồn tại");
        }

        User user = new User();
        user.setUsername(dto.getUsername());

        // Mã hóa mật khẩu bằng BCrypt trước khi lưu vào database
        // Database sẽ lưu $2a$10$... thay vì mật khẩu gốc
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setEnabled(true);

        // Gán roles cho user
        Set<Role> roles = new HashSet<>();
        if (dto.getRoles() == null || dto.getRoles().isEmpty()) {
            // Mặc định gán role USER nếu không chỉ định
            Role defaultRole = roleRepository.findByName("USER")
                    .orElseThrow(() -> new RuntimeException("Role USER không tồn tại"));
            roles.add(defaultRole);
        } else {
            for (String roleName : dto.getRoles()) {
                Role role = roleRepository.findByName(roleName)
                        .orElseThrow(() -> new RuntimeException("Role không tồn tại: " + roleName));
                roles.add(role);
            }
        }
        user.setRoles(roles);

        userRepository.save(user);
        return ResponseEntity.ok("Đăng ký thành công cho: " + dto.getUsername());
    }

    // POST /auth/login
    // Xác thực người dùng — Spring Security tự gọi CustomUserDetailsService
    // và BCryptPasswordEncoder để kiểm tra mật khẩu
    @PostMapping("/login")
    public ResponseEntity<String> login(@RequestBody UserLoginDto dto) {

        // AuthenticationManager gọi CustomUserDetailsService.loadUserByUsername()
        // rồi dùng BCryptPasswordEncoder.matches() để kiểm tra mật khẩu
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(dto.getUsername(), dto.getPassword())
        );

        // Lưu thông tin xác thực vào SecurityContext
        SecurityContextHolder.getContext().setAuthentication(authentication);

        return ResponseEntity.ok("Đăng nhập thành công: " + authentication.getName());
    }

    // GET /auth/me — kiểm tra thông tin người dùng hiện tại
    @GetMapping("/me")
    public ResponseEntity<String> me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(401).body("Chưa đăng nhập");
        }
        return ResponseEntity.ok("Người dùng hiện tại: " + authentication.getName()
                + " | Quyền: " + authentication.getAuthorities());
    }
}
```

---

## 7.13. Controller kiểm tra phân quyền `LibraryController.java`

```java
package com.example.edulibrary.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LibraryController {

    // Ai cũng truy cập được (chưa đăng nhập cũng được)
    @GetMapping("/")
    public ResponseEntity<String> home() {
        return ResponseEntity.ok("Chào mừng đến EduLibrary Corp!");
    }

    // Chỉ cần đăng nhập — USER, LIBRARIAN, ADMIN đều truy cập được
    @GetMapping("/library/books")
    public ResponseEntity<String> getBooks() {
        return ResponseEntity.ok("Danh sách sách: [Clean Code, Effective Java, ...]");
    }

    // Chỉ LIBRARIAN hoặc ADMIN mới truy cập được
    @GetMapping("/library/manage")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public ResponseEntity<String> manageBooks() {
        return ResponseEntity.ok("Quản lý sách: thêm, sửa, xóa sách");
    }

    // Chỉ ADMIN mới truy cập được
    @GetMapping("/admin/users")
    public ResponseEntity<String> manageUsers() {
        return ResponseEntity.ok("Quản lý người dùng: danh sách toàn bộ user");
    }
}
```

---

## 7.14. Dữ liệu khởi tạo `data.sql`

File này chạy tự động khi ứng dụng khởi động, tạo sẵn các role và tài khoản test.

Mật khẩu `password123` sau khi hash BCrypt:

```text
$2a$10$slYQmyNdgTY1yx6Qu3Gdkey5ZkMpAjKfg6nIDJ2hAl4ZT17LDXFHO
```

```sql
-- Tạo roles
INSERT INTO roles (name) VALUES ('USER');
INSERT INTO roles (name) VALUES ('LIBRARIAN');
INSERT INTO roles (name) VALUES ('ADMIN');

-- Tạo tài khoản test (mật khẩu gốc là "password123", đã hash BCrypt)
INSERT INTO users (username, password, enabled)
VALUES ('user01', '$2a$10$slYQmyNdgTY1yx6Qu3Gdkey5ZkMpAjKfg6nIDJ2hAl4ZT17LDXFHO', true);

INSERT INTO users (username, password, enabled)
VALUES ('librarian01', '$2a$10$slYQmyNdgTY1yx6Qu3Gdkey5ZkMpAjKfg6nIDJ2hAl4ZT17LDXFHO', true);

INSERT INTO users (username, password, enabled)
VALUES ('admin01', '$2a$10$slYQmyNdgTY1yx6Qu3Gdkey5ZkMpAjKfg6nIDJ2hAl4ZT17LDXFHO', true);

-- Gán role cho user01 -> USER
INSERT INTO user_roles (user_id, role_id)
VALUES (
    (SELECT id FROM users WHERE username = 'user01'),
    (SELECT id FROM roles WHERE name = 'USER')
);

-- Gán role cho librarian01 -> USER + LIBRARIAN
INSERT INTO user_roles (user_id, role_id)
VALUES (
    (SELECT id FROM users WHERE username = 'librarian01'),
    (SELECT id FROM roles WHERE name = 'USER')
);
INSERT INTO user_roles (user_id, role_id)
VALUES (
    (SELECT id FROM users WHERE username = 'librarian01'),
    (SELECT id FROM roles WHERE name = 'LIBRARIAN')
);

-- Gán role cho admin01 -> USER + ADMIN
INSERT INTO user_roles (user_id, role_id)
VALUES (
    (SELECT id FROM users WHERE username = 'admin01'),
    (SELECT id FROM roles WHERE name = 'USER')
);
INSERT INTO user_roles (user_id, role_id)
VALUES (
    (SELECT id FROM users WHERE username = 'admin01'),
    (SELECT id FROM roles WHERE name = 'ADMIN')
);
```

---

## 7.15. Kiểm tra bằng curl

Đăng ký tài khoản mới:

```bash
curl -X POST http://localhost:8080/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"newuser","password":"mypassword","roles":["USER"]}'
```

Đăng nhập với tài khoản có sẵn:

```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin01","password":"password123"}'
```

Truy cập endpoint chỉ dành cho ADMIN (cần đăng nhập trước):

```bash
curl -X GET http://localhost:8080/admin/users \
  -u admin01:password123
```

Kết quả mong đợi:

```text
POST /auth/register  -> 200 Đăng ký thành công
POST /auth/login     -> 200 Đăng nhập thành công: admin01 | Quyền: [ROLE_USER, ROLE_ADMIN]
GET  /admin/users    -> 200 Quản lý người dùng: ...  (với admin01)
GET  /admin/users    -> 403 Forbidden              (với user01)
GET  /library/books  -> 200 Danh sách sách: ...    (với user01)
```

---

## 8. Kết luận

`UserDetailsService` và `PasswordEncoder` là hai thành phần rất quan trọng trong Spring Security.

`UserDetailsService` chịu trách nhiệm lấy thông tin người dùng từ database.

`PasswordEncoder` chịu trách nhiệm mã hóa và kiểm tra mật khẩu.

Không nên dùng tài khoản cứng trong bộ nhớ cho hệ thống thực tế vì thiếu linh hoạt và khó quản lý.

Không được lưu mật khẩu dạng plain text hoặc dùng `NoOpPasswordEncoder` vì nếu database bị lộ, toàn bộ mật khẩu người dùng sẽ bị lộ ngay lập tức.

`BCryptPasswordEncoder` được khuyến nghị vì:

* Hash một chiều.
* Có salt tự động.
* Chống rainbow table tốt hơn.
* Làm chậm brute-force attack.
* Tích hợp tốt với Spring Security.

Kiến trúc phù hợp cho EduLibrary Corp là xây dựng `CustomUserDetailsService` để lấy user từ database, dùng `BCryptPasswordEncoder` để kiểm tra mật khẩu và dùng roles để phân quyền truy cập tài nguyên.
