package com.haui.FoodApp.exception;

import com.haui.FoodApp.response.Response;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BadRequestException.class)
    ResponseEntity<Response<Void>> badRequest(BadRequestException exception) {
        return error(400, exception.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    ResponseEntity<Response<Void>> conflict(ConflictException exception) {
        return error(409, exception.getMessage());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class,
            ConstraintViolationException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class, HandlerMethodValidationException.class})
    ResponseEntity<Response<Void>> invalidInput() {
        return error(400, "Dữ liệu đầu vào không hợp lệ");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Response<Void>> fileTooLarge() {
        return error(413, "Ảnh đại diện không được vượt quá 5 MB");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<Response<Void>> unsupportedContent() {
        return error(415, "Định dạng dữ liệu không được hỗ trợ");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Response<Void>> databaseConflict(DataIntegrityViolationException exception) {
        // Ràng buộc PostgreSQL vẫn có hiệu lực khi nhiều request cùng vượt qua bước kiểm tra.
        if (exception.getCause() instanceof org.hibernate.exception.ConstraintViolationException constraint) {
            String name = constraint.getConstraintName();
            if ("23505".equals(constraint.getSQLState())) {
                if ("users_email_key".equals(name)) {
                    return error(409, "Email đã tồn tại");
                }
                if ("roles_role_key".equals(name)) {
                    return error(409, "Vai trò đã tồn tại");
                }
                if ("reviews_user_id_menu_id_order_id_key".equals(name)) {
                    return error(409, "Bạn đã đánh giá món này trong đơn hàng");
                }
            }
            if ("23503".equals(constraint.getSQLState()) && "users_roles_role_id_fkey".equals(name)) {
                return error(409, "Vai trò đang được sử dụng");
            }
        }
        return internal(exception);
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<Response<Void>> unauthorized() {
        return error(401, "Email hoặc mật khẩu không chính xác");
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<Response<Void>> forbidden() {
        return error(403, "Không đủ quyền truy cập");
    }

    @ExceptionHandler({NotFoundException.class, NoResourceFoundException.class})
    ResponseEntity<Response<Void>> notFound() {
        return error(404, "Không tìm thấy tài nguyên");
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Response<Void>> status(ResponseStatusException ex) {
        int code = ex.getStatusCode().value();
        return switch (code) {
            case 400, 409, 413, 415, 503 -> error(code, ex.getReason());
            case 401 -> unauthorized();
            case 403 -> forbidden();
            case 404 -> notFound();
            default -> error(code, code >= 500 ? "Lỗi hệ thống" : "Yêu cầu không hợp lệ");
        };
    }

    @ExceptionHandler({InternalAuthenticationServiceException.class, Exception.class})
    ResponseEntity<Response<Void>> internal(Exception ex) {
        log.error("Lỗi xử lý yêu cầu: {}", ex.getClass().getName());
        return error(500, "Lỗi hệ thống");
    }

    private ResponseEntity<Response<Void>> error(int status, String message) {
        Response<Void> response = Response.<Void>builder()
                .statusCode(status)
                .message(message)
                .build();

        return ResponseEntity.status(status).body(response);
    }
}
