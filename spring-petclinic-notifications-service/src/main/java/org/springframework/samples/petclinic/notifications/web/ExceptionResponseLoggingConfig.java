package org.springframework.samples.petclinic.notifications.web;

import java.util.List;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class ExceptionResponseLoggingConfig implements WebMvcConfigurer {

    @Override
    public void extendHandlerExceptionResolvers(List<HandlerExceptionResolver> resolvers) {
        resolvers.add(0, new ErrorResponseLoggingResolver());
    }

    private static final class ErrorResponseLoggingResolver implements HandlerExceptionResolver {

        private static final Logger LOG = LoggerFactory.getLogger(ErrorResponseLoggingResolver.class);

        @Override
        public ModelAndView resolveException(HttpServletRequest request, HttpServletResponse response,
            Object handler, Exception ex) {
            HttpStatus status = resolveStatus(ex);
            LOG.warn("[response from notifications-service to api-gateway] {} {}: {} {} - {}",
                request.getMethod(), request.getRequestURI(), status.value(), status.getReasonPhrase(), describe(ex));
            return null;
        }

        private static HttpStatus resolveStatus(Exception ex) {
            ResponseStatus responseStatus = AnnotatedElementUtils.findMergedAnnotation(ex.getClass(), ResponseStatus.class);
            if (responseStatus != null) {
                return responseStatus.value();
            }
            if (ex instanceof ErrorResponse errorResponse) {
                HttpStatusCode statusCode = errorResponse.getStatusCode();
                HttpStatus status = HttpStatus.resolve(statusCode.value());
                if (status != null) {
                    return status;
                }
            }
            return HttpStatus.INTERNAL_SERVER_ERROR;
        }

        private static String describe(Exception ex) {
            if (ex instanceof MethodArgumentNotValidException validationException) {
                String details = validationException.getBindingResult().getFieldErrors().stream()
                    .map(fieldError -> fieldError.getField() + ": " + fieldError.getDefaultMessage())
                    .collect(Collectors.joining("; "));
                if (!details.isEmpty()) {
                    return details;
                }
            }
            String message = ex.getMessage();
            return message != null && !message.isBlank() ? message : ex.getClass().getSimpleName();
        }
    }
}
