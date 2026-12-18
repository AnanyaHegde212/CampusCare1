package com.campuscare;

import com.campuscare.model.AppUser;
import com.campuscare.model.Department;
import com.campuscare.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;

@SpringBootApplication
public class CampuscareApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampuscareApplication.class, args);
    }

    /**
     * Creates the initial super administrator only when explicitly enabled and
     * when credentials are supplied through environment variables.
     */
    @Bean
    CommandLineRunner bootstrapSuperAdmin(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap.admin.enabled:false}") boolean enabled,
            @Value("${app.bootstrap.admin.username:}") String username,
            @Value("${app.bootstrap.admin.password:}") String password,
            @Value("${app.bootstrap.admin.name:}") String name,
            @Value("${app.bootstrap.admin.email:}") String email) {
        return args -> {
            if (!enabled) {
                return;
            }
            if (!StringUtils.hasText(username) || !StringUtils.hasText(password)
                    || !StringUtils.hasText(name) || !StringUtils.hasText(email)) {
                throw new IllegalStateException("Super Admin bootstrap is enabled but one or more BOOTSTRAP_ADMIN_* values are missing.");
            }
            if (password.length() < 12) {
                throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD must contain at least 12 characters.");
            }
            if (userRepository.findByUsername(username.trim()).isPresent()) {
                return;
            }

            AppUser admin = new AppUser();
            admin.setUsername(username.trim());
            admin.setPassword(passwordEncoder.encode(password));
            admin.setName(name.trim());
            admin.setEmail(email.trim());
            admin.setRole("ROLE_SUPER_ADMIN");
            admin.setDepartment((Department) null);
            userRepository.save(admin);
        };
    }
}
