package com.vitta.vittaBackend.treatment.dto;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Coerência do cronograma, com o erro no campo certo: término não antes do início (quando os dois vêm) e,
 * quando a frequência vem, os campos que ela exige e só eles ({@code INTERVAL}: {@code intervalHours} e
 * {@code firstDoseTime} opcional; {@code FIXED_TIMES}: {@code times}).
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidSchedule.Validator.class)
@interface ValidSchedule {

    String message() default "Cronograma inválido.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ValidSchedule, ScheduleFields> {

        @Override
        public boolean isValid(ScheduleFields value, ConstraintValidatorContext context) {
            if (value == null) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            boolean valid = true;

            if (value.startDate() != null && value.endDate() != null && value.endDate().isBefore(value.startDate())) {
                valid = reject(context, "endDate", TreatmentValidation.END_BEFORE_START);
            }

            if (value.frequencyType() == null) {
                return valid;
            }
            switch (value.frequencyType()) {
                case INTERVAL -> {
                    if (value.intervalHours() == null) {
                        valid = reject(context, "intervalHours", TreatmentValidation.INTERVAL_REQUIRED);
                    }
                    if (value.times() != null) {
                        valid = reject(context, "times", TreatmentValidation.TIMES_NOT_ALLOWED);
                    }
                }
                case FIXED_TIMES -> {
                    if (value.times() == null || value.times().isEmpty()) {
                        valid = reject(context, "times", TreatmentValidation.TIMES_REQUIRED);
                    }
                    if (value.intervalHours() != null) {
                        valid = reject(context, "intervalHours", TreatmentValidation.INTERVAL_NOT_ALLOWED);
                    }
                    if (value.firstDoseTime() != null) {
                        valid = reject(context, "firstDoseTime", TreatmentValidation.FIRST_DOSE_NOT_ALLOWED);
                    }
                }
            }
            return valid;
        }

        private static boolean reject(ConstraintValidatorContext context, String field, String message) {
            context.buildConstraintViolationWithTemplate(message).addPropertyNode(field).addConstraintViolation();
            return false;
        }
    }
}
