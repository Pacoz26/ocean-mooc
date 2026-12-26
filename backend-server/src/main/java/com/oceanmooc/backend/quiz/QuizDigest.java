package com.oceanmooc.backend.quiz;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;

final class QuizDigest {

    private QuizDigest() {
    }

    static String submissionDigest(Long quizId, Map<Long, NormalizedAnswer> answers) {
        StringBuilder builder = new StringBuilder("quiz=").append(quizId);
        for (Map.Entry<Long, NormalizedAnswer> entry : new TreeMap<>(answers).entrySet()) {
            NormalizedAnswer answer = entry.getValue();
            builder.append("|q=").append(entry.getKey());
            if (answer.selectedOptionId() != null) {
                builder.append(":o=").append(answer.selectedOptionId());
            } else {
                builder.append(":b=").append(answer.booleanAnswer());
            }
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(
                    digest.digest(builder.toString().getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 not available", exception);
        }
    }

    record NormalizedAnswer(Long questionId, String selectedOptionId, Boolean booleanAnswer) {
    }
}
