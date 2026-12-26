package com.oceanmooc.backend.common.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Constraint(
   validatedBy = {Utf8ByteLengthValidator.class}
)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface Utf8ByteLength {
   int max();

   String message() default "must be at most {max} bytes in UTF-8";

   Class<?>[] groups() default {};

   Class<? extends Payload>[] payload() default {};
}
