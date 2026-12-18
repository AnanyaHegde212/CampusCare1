package com.campuscare.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.persistence.OptimisticLockException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URI;

@ControllerAdvice
public class FileUploadExceptionAdvice {

    /**
     * A shared administrative grievance is claimed by its first department admin.
     * If two admins submit an update at the same time, Hibernate's @Version check
     * rejects the stale write; return a conflict instead of silently overwriting it.
     */
    @ExceptionHandler({ObjectOptimisticLockingFailureException.class, OptimisticLockException.class})
    public ResponseEntity<String> handleConcurrentGrievanceUpdate(Exception exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body("This grievance was updated by another administrator. Refresh the dashboard and review its latest status before trying again.");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String handleMaxSizeException(MaxUploadSizeExceededException exception,
                                         HttpServletRequest request,
                                         RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("error",
                "File upload failed: the file exceeds the configured upload limit. Please choose a smaller file.");

        // Accept only a same-origin Referer. Never redirect to an arbitrary external URL.
        String referer = request.getHeader("Referer");
        if (referer != null && !referer.isBlank()) {
            try {
                URI candidate = URI.create(referer);
                String requestHost = request.getServerName();
                int requestPort = request.getServerPort();
                int candidatePort = candidate.getPort() < 0
                        ? ("https".equalsIgnoreCase(candidate.getScheme()) ? 443 : 80)
                        : candidate.getPort();
                int expectedPort = request.isSecure() ? 443 : 80;
                if (candidate.getHost() != null
                        && candidate.getHost().equalsIgnoreCase(requestHost)
                        && candidatePort == (requestPort > 0 ? requestPort : expectedPort)
                        && candidate.getRawPath() != null
                        && candidate.getRawPath().startsWith("/")
                        && !candidate.getRawPath().startsWith("//")) {
                    String localTarget = candidate.getRawPath()
                            + (candidate.getRawQuery() == null ? "" : "?" + candidate.getRawQuery());
                    return "redirect:" + localTarget;
                }
            } catch (IllegalArgumentException ignored) {
                // Ignore malformed Referer values and use the known local fallback.
            }
        }
        return "redirect:/student/file-grievance?error";
    }
}
