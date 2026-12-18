package com.campuscare.controller;

import com.campuscare.model.AppUser;
import com.campuscare.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.util.StringUtils;

import java.util.Locale;

@Controller
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthController(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/signup")
    public String signupPage() {
        return "signup";
    }

    @PostMapping("/register")
    public String registerUser(
            @RequestParam String name,
            @RequestParam String email,
            @RequestParam String username,
            @RequestParam String password,
            RedirectAttributes redirectAttributes) {

        String normalizedName = name == null ? "" : name.trim();
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        String normalizedUsername = username == null ? "" : username.trim();

        if (!StringUtils.hasText(normalizedName) || !StringUtils.hasText(normalizedEmail)
                || !StringUtils.hasText(normalizedUsername) || !StringUtils.hasText(password)) {
            redirectAttributes.addFlashAttribute("error", "Please complete all required fields.");
            return "redirect:/signup";
        }
        if (normalizedName.length() > 100 || normalizedEmail.length() > 254
                || !normalizedEmail.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            redirectAttributes.addFlashAttribute("error", "Enter a valid name and email address.");
            return "redirect:/signup";
        }
        if (!normalizedUsername.matches("[A-Za-z0-9._-]{3,40}")) {
            redirectAttributes.addFlashAttribute("error", "Username must be 3–40 characters and use only letters, numbers, dot, underscore, or hyphen.");
            return "redirect:/signup";
        }
        if (password.length() < 8 || password.length() > 72) {
            redirectAttributes.addFlashAttribute("error", "Password must be between 8 and 72 characters.");
            return "redirect:/signup";
        }
        if (userRepository.findByUsername(normalizedUsername).isPresent()) {
            redirectAttributes.addFlashAttribute("error", "Username is already taken.");
            return "redirect:/signup";
        }
        if (userRepository.findByEmailIgnoreCase(normalizedEmail).isPresent()) {
            redirectAttributes.addFlashAttribute("error", "An account already exists for this email address.");
            return "redirect:/signup";
        }

        AppUser newUser = new AppUser();
        newUser.setName(normalizedName);
        newUser.setEmail(normalizedEmail);
        newUser.setUsername(normalizedUsername);
        newUser.setPassword(passwordEncoder.encode(password));
        newUser.setRole("ROLE_STUDENT");
        userRepository.save(newUser);

        redirectAttributes.addFlashAttribute("success", "Account created successfully. Please log in.");
        return "redirect:/login";
    }
}
