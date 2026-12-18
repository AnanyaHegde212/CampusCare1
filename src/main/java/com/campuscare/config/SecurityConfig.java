package com.campuscare.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // CSRF stays enabled. POST forms include the Spring Security token.
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/", "/login", "/signup", "/register",
                    "/track", "/track-grievance", "/error",
                    "/css/**", "/js/**", "/images/**", "/favicon.ico"
                ).permitAll()
                .requestMatchers("/api/admin/**").hasRole("SUPER_ADMIN")
                // Legacy redirect only: Super Admins are sent to their own dashboard, not an ops queue.
                .requestMatchers("/admin/dashboard").hasAnyRole("DEPT_ADMIN", "SUPER_ADMIN")
                .requestMatchers("/admin/grievances", "/admin/update-status").hasRole("SUPER_ADMIN")
                // Operational dashboards and update endpoints are department-admin-only.
                .requestMatchers("/admin/hostel/**", "/admin/college/**", "/admin/grievance/**").hasRole("DEPT_ADMIN")
                .requestMatchers("/student/**", "/grievance", "/my-grievances", "/success").hasRole("STUDENT")
                .requestMatchers("/dept-admin/**").hasRole("DEPT_ADMIN")
                .requestMatchers("/admin/**").denyAll()
                .requestMatchers("/super-admin/**").hasRole("SUPER_ADMIN")
                .requestMatchers("/reviewer/**").hasRole("INDEPENDENT_REVIEWER")
                .requestMatchers("/attachments/**", "/files/**").authenticated()
                .requestMatchers("/dashboard").authenticated()
                .anyRequest().authenticated()
            )
            .exceptionHandling(exceptions -> exceptions.accessDeniedPage("/error"))
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/dashboard", true)
                .failureUrl("/login?error")
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .permitAll()
            );
        return http.build();
    }
}
