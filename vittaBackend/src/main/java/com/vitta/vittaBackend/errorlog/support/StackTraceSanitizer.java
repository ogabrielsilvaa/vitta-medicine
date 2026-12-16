package com.vitta.vittaBackend.errorlog.support;

import com.vitta.vittaBackend.errorlog.enums.ErrorSource;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Resume uma exceção sem as mensagens (podem trazer e-mail ou outros valores do banco): só os tipos da cadeia de
 * causas e as linhas de código, priorizando as do Vitta.
 */
public final class StackTraceSanitizer {

    public static final int MAX_LENGTH = 4000;
    static final int MAX_FRAMES_PER_ERROR = 10;
    static final int ALWAYS_KEPT_FRAMES = 3;
    static final int MAX_CAUSES = 5;

    private static final String APP_PACKAGE = "com.vitta.";
    private static final String TRUNCATED_SUFFIX = "\n...";

    private StackTraceSanitizer() {
    }

    public static String sanitize(Throwable error) {
        StringBuilder text = new StringBuilder();
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = error;
        int depth = 0;
        while (current != null && depth < MAX_CAUSES && seen.add(current)) {
            if (depth > 0) {
                text.append("Caused by: ");
            }
            text.append(current.getClass().getName()).append('\n');
            appendFrames(text, current.getStackTrace());
            current = current.getCause();
            depth++;
        }
        return truncate(text.toString().stripTrailing());
    }

    public static String rootCauseType(Throwable error) {
        return rootCause(error).getClass().getName();
    }

    /** Identifica falhas iguais: origem, tipos e primeiro método do Vitta envolvido (sem a linha, que muda a cada versão). */
    public static String fingerprint(ErrorSource source, Throwable error) {
        String key = source + "|" + error.getClass().getName() + "|" + rootCauseType(error) + "|" + firstAppMethod(error);
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }

    private static void appendFrames(StringBuilder text, StackTraceElement[] frames) {
        int kept = 0;
        for (int i = 0; i < frames.length && kept < MAX_FRAMES_PER_ERROR; i++) {
            if (i < ALWAYS_KEPT_FRAMES || isApp(frames[i])) {
                text.append("    at ").append(format(frames[i])).append('\n');
                kept++;
            }
        }
        int omitted = frames.length - kept;
        if (omitted > 0) {
            text.append("    ... ").append(omitted).append(" omitidas\n");
        }
    }

    private static String format(StackTraceElement frame) {
        return frame.getClassName() + "." + frame.getMethodName()
                + "(" + frame.getFileName() + ":" + frame.getLineNumber() + ")";
    }

    private static String firstAppMethod(Throwable error) {
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Throwable current = error; current != null && seen.add(current); current = current.getCause()) {
            for (StackTraceElement frame : current.getStackTrace()) {
                if (isApp(frame)) {
                    return frame.getClassName() + "." + frame.getMethodName();
                }
            }
        }
        return "";
    }

    private static Throwable rootCause(Throwable error) {
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = error;
        while (current.getCause() != null && seen.add(current)) {
            current = current.getCause();
        }
        return current;
    }

    private static boolean isApp(StackTraceElement frame) {
        return frame.getClassName().startsWith(APP_PACKAGE);
    }

    private static String truncate(String text) {
        if (text.length() <= MAX_LENGTH) {
            return text;
        }
        return text.substring(0, MAX_LENGTH - TRUNCATED_SUFFIX.length()) + TRUNCATED_SUFFIX;
    }
}
