package com.oceanmooc.backend.course;

import com.oceanmooc.backend.common.BusinessException;
import com.oceanmooc.backend.common.ErrorCode;
import java.net.URI;
import java.net.URISyntaxException;

final class CourseValidation {
   private CourseValidation() {
   }

   static String requireText(String value, String field, int maxLength) {
      if (value != null && !value.isBlank()) {
         String trimmed = value.trim();
         if (trimmed.length() > maxLength) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be at most " + maxLength + " characters");
         } else {
            return trimmed;
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must not be blank");
      }
   }

   static String optionalText(String value, String field, int maxLength) {
      if (value != null && !value.isBlank()) {
         String trimmed = value.trim();
         if (trimmed.length() > maxLength) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be at most " + maxLength + " characters");
         } else {
            return trimmed;
         }
      } else {
         return null;
      }
   }

   static String optionalHttpUrl(String value, String field) {
      return value != null && !value.isBlank() ? requireHttpUrl(value, field) : null;
   }

   static String requireHttpUrl(String value, String field) {
      if (value != null && !value.isBlank()) {
         String trimmed = value.trim();
         if (trimmed.length() > 512) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be at most 512 characters");
         } else {
            try {
               URI uri = new URI(trimmed);
               String scheme = uri.getScheme();
               if (scheme != null && (scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https")) && uri.getHost() != null && !uri.getHost().isBlank() && uri.getUserInfo() == null) {
                  return trimmed;
               } else {
                  throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be an http or https URL without credentials");
               }
            } catch (URISyntaxException var5) {
               throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must be a valid http or https URL");
            }
         }
      } else {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, field + ": must not be blank");
      }
   }

   static void validatePage(int page, int size) {
      if (page < 0) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "page: must be >= 0");
      } else if (size < 1 || size > 100) {
         throw new BusinessException(ErrorCode.VALIDATION_ERROR, "size: must be between 1 and 100");
      }
   }
}
