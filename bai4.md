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

## 7. Phác thảo code giải pháp

## 7.1. Entity User

```java
@Entity
@Table(name = "users")
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String username;

    private String password;

    private boolean enabled;

    @ElementCollection(fetch = FetchType.EAGER)
    private Set<String> roles;
}
```

---

## 7.2. UserRepository

```java
public interface UserRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByUsername(String username);
}
```

---

## 7.3. CustomUserDetailsService

```java
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {

        UserEntity user = userRepository.findByUsername(username)
            .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        String[] roles = user.getRoles().toArray(new String[0]);

        return User.builder()
            .username(user.getUsername())
            .password(user.getPassword())
            .roles(roles)
            .disabled(!user.isEnabled())
            .build();
    }
}
```

---

## 7.4. PasswordEncoder Bean

```java
@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
```

---

## 7.5. Mã hóa mật khẩu khi tạo user mới

```java
String rawPassword = "password123";
String encodedPassword = passwordEncoder.encode(rawPassword);

UserEntity user = new UserEntity();
user.setUsername("admin");
user.setPassword(encodedPassword);
user.setEnabled(true);
user.setRoles(Set.of("USER", "ADMIN"));

userRepository.save(user);
```

Database sẽ không lưu:

```text
password123
```

Mà lưu dạng hash:

```text
$2a$10$...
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
