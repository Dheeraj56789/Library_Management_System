package com.librasphere.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = IsbnValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidIsbn {
    String message() default "Invalid ISBN format (must be a valid 10- or 13-digit ISBN)";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
