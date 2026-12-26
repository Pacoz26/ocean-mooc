package com.oceanmooc.backend.common;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    public static final String CORRELATION_ID_HEADER = "X-Correlation-Id";

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final ObjectMapper objectMapper;

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException exception) {
        ErrorCode errorCode = exception.getErrorCode();
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.error(errorCode, exception.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationException(
            MethodArgumentNotValidException exception
    ) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .orElse("Invalid request");
        return ResponseEntity
                .status(ErrorCode.VALIDATION_ERROR.getStatus())
                .body(ApiResponse.error(ErrorCode.VALIDATION_ERROR, message));
    }

    /**
     * Covers malformed JSON and values that cannot be bound to the request DTO.
     * Jackson messages may quote the raw body, so neither the message nor the body
     * is echoed to the client or written to the log.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadableRequestBody(
            HttpMessageNotReadableException exception
    ) {
        log.debug("Rejected unreadable request body ({})", exception.getClass().getSimpleName());
        return ResponseEntity
                .status(ErrorCode.BAD_REQUEST.getStatus())
                .body(ApiResponse.error(
                        ErrorCode.BAD_REQUEST,
                        "Malformed or invalid JSON request body"
                ));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleArgumentTypeMismatch(
            MethodArgumentTypeMismatchException exception
    ) {
        return ResponseEntity
                .status(ErrorCode.BAD_REQUEST.getStatus())
                .body(ApiResponse.error(
                        ErrorCode.BAD_REQUEST,
                        "Invalid value for parameter '" + exception.getName() + "'"
                ));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingParameter(
            MissingServletRequestParameterException exception
    ) {
        return ResponseEntity
                .status(ErrorCode.BAD_REQUEST.getStatus())
                .body(ApiResponse.error(
                        ErrorCode.BAD_REQUEST,
                        "Missing required parameter '" + exception.getParameterName() + "'"
                ));
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<Void>> handleOptimisticLockingFailure(
            OptimisticLockingFailureException exception
    ) {
        return ResponseEntity
                .status(ErrorCode.VERSION_CONFLICT.getStatus())
                .body(ApiResponse.error(ErrorCode.VERSION_CONFLICT, "Version conflict"));
    }

    @ExceptionHandler(jakarta.persistence.OptimisticLockException.class)
    public ResponseEntity<ApiResponse<Void>> handleJpaOptimisticLockFailure(
            jakarta.persistence.OptimisticLockException exception
    ) {
        return ResponseEntity
                .status(ErrorCode.VERSION_CONFLICT.getStatus())
                .body(ApiResponse.error(ErrorCode.VERSION_CONFLICT, "Version conflict"));
    }

    @ExceptionHandler({
            PessimisticLockingFailureException.class,
            jakarta.persistence.PessimisticLockException.class
    })
    public ResponseEntity<ApiResponse<Void>> handlePessimisticLockFailure(Exception exception) {
        return ResponseEntity
                .status(ErrorCode.ORDER_CONFLICT.getStatus())
                .body(ApiResponse.error(
                        ErrorCode.ORDER_CONFLICT,
                        "Concurrent modification conflict; refresh and retry"
                ));
    }

    /**
     * Database unique constraints are the last line of defence for concurrent
     * sibling writes. Translate known constraint names into stable 409 codes
     * instead of leaking a 500 for a duplicate create, rename or reorder race.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataIntegrityViolation(
            DataIntegrityViolationException exception
    ) {
        String detail = deepestMessage(exception).toLowerCase(Locale.ROOT);
        if (detail.contains("uk_video_progress_student_video")) {
            return ResponseEntity
                    .status(ErrorCode.REQUEST_CONFLICT.getStatus())
                    .body(ApiResponse.error(
                            ErrorCode.REQUEST_CONFLICT,
                            "Video progress was initialized concurrently; refresh and retry"
                    ));
        }
        if (detail.contains("uk_quiz_submission_student_request")) {
            return ResponseEntity
                    .status(ErrorCode.REQUEST_CONFLICT.getStatus())
                    .body(ApiResponse.error(
                            ErrorCode.REQUEST_CONFLICT,
                            "Submission requestId already used with a different payload"
                    ));
        }
        if (detail.contains("uk_note_student_request")) {
            return ResponseEntity
                    .status(ErrorCode.REQUEST_CONFLICT.getStatus())
                    .body(ApiResponse.error(
                            ErrorCode.REQUEST_CONFLICT,
                            "Note requestId already used with a different payload"
                    ));
        }
        if (detail.contains("uk_enrollment_student_course")) {
            return ResponseEntity
                    .status(ErrorCode.ENROLLMENT_CONFLICT.getStatus())
                    .body(ApiResponse.error(
                            ErrorCode.ENROLLMENT_CONFLICT,
                            "Enrollment already exists"
                    ));
        }
        if (detail.contains("uk_category_parent_name")) {
            return ResponseEntity
                    .status(ErrorCode.CATEGORY_NAME_TAKEN.getStatus())
                    .body(ApiResponse.error(
                            ErrorCode.CATEGORY_NAME_TAKEN,
                            "name: already exists under the same parent"
                    ));
        }
        if (detail.contains("uk_category_parent_sort")
                || detail.contains("uk_chapter_course_sort")
                || detail.contains("uk_video_chapter_sort")
                || detail.contains("uk_attachment_chapter_sort")
                || detail.contains("duplicate entry")
                || detail.contains("unique index or primary key violation")) {
            return ResponseEntity
                    .status(ErrorCode.ORDER_CONFLICT.getStatus())
                    .body(ApiResponse.error(
                            ErrorCode.ORDER_CONFLICT,
                            "Concurrent write conflict; refresh and retry"
                    ));
        }
        log.error("Unhandled data integrity violation [type={}]", exception.getClass().getName());
        return ResponseEntity
                .status(ErrorCode.ORDER_CONFLICT.getStatus())
                .body(ApiResponse.error(
                        ErrorCode.ORDER_CONFLICT,
                        "Concurrent write conflict; refresh and retry"
                ));
    }

    private static String deepestMessage(Throwable throwable) {
        Throwable current = throwable;
        String message = "";
        while (current != null) {
            if (current.getMessage() != null && !current.getMessage().isBlank()) {
                message = current.getMessage();
            }
            current = current.getCause();
        }
        return message;
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Void>> handleAuthenticationException(
            AuthenticationException exception
    ) {
        return ResponseEntity
                .status(ErrorCode.BAD_CREDENTIALS.getStatus())
                .body(ApiResponse.error(ErrorCode.BAD_CREDENTIALS, "Invalid username or password"));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnsupportedMediaType(
            HttpMediaTypeNotSupportedException exception
    ) {
        ResponseEntity.BodyBuilder builder = ResponseEntity
                .status(ErrorCode.UNSUPPORTED_MEDIA_TYPE.getStatus());
        List<MediaType> supportedTypes = exception.getSupportedMediaTypes();
        if (supportedTypes != null && !supportedTypes.isEmpty()) {
            builder.header(HttpHeaders.ACCEPT, MediaType.toString(supportedTypes));
        }
        return builder.body(ApiResponse.error(
                ErrorCode.UNSUPPORTED_MEDIA_TYPE,
                "Unsupported media type"
        ));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodNotAllowed(
            HttpRequestMethodNotSupportedException exception
    ) {
        ResponseEntity.BodyBuilder builder = ResponseEntity
                .status(ErrorCode.METHOD_NOT_ALLOWED.getStatus());
        Set<HttpMethod> supportedMethods = exception.getSupportedHttpMethods();
        if (supportedMethods != null && !supportedMethods.isEmpty()) {
            builder.allow(supportedMethods.toArray(HttpMethod[]::new));
        }
        return builder.body(ApiResponse.error(
                ErrorCode.METHOD_NOT_ALLOWED,
                "Method not allowed"
        ));
    }

    /**
     * A 406 response cannot use normal message-converter negotiation, because the
     * client's {@code Accept} header is exactly what failed negotiation. Write the
     * unified envelope directly as JSON so the response is not renegotiated.
     */
    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<Void> handleNotAcceptable(
            HttpServletResponse response
    ) throws IOException {
        response.setStatus(HttpStatus.NOT_ACCEPTABLE.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(
                response.getWriter(),
                ApiResponse.error(ErrorCode.NOT_ACCEPTABLE, "Not acceptable")
        );
        return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE).build();
    }

    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<ApiResponse<Void>> handleNotFound(Exception exception) {
        return ResponseEntity
                .status(ErrorCode.NOT_FOUND.getStatus())
                .body(ApiResponse.error(ErrorCode.NOT_FOUND, "Resource not found"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpectedException(
            Exception exception,
            HttpServletRequest request
    ) {
        String correlationId = UUID.randomUUID().toString();
        // Request bodies (which may contain passwords) are never logged here.
        log.error(
                "Unhandled exception on {} {} [correlationId={}, type={}]",
                request.getMethod(),
                request.getRequestURI(),
                correlationId,
                exception.getClass().getName()
        );
        // Full stack traces are restricted to explicit DEBUG diagnostics; the
        // production default (INFO) records only the sanitized fields above.
        log.debug("Unhandled exception detail [correlationId={}]", correlationId, exception);
        return ResponseEntity
                .status(ErrorCode.INTERNAL_ERROR.getStatus())
                .header(CORRELATION_ID_HEADER, correlationId)
                .body(ApiResponse.error(ErrorCode.INTERNAL_ERROR, "Internal server error"));
    }
}
