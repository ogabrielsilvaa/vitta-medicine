package com.vitta.vittaBackend.errorlog.support;

import com.vitta.vittaBackend.errorlog.enums.ErrorSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StackTraceSanitizerTest {

    @Test
    @DisplayName("Nunca guarda a mensagem das exceções, nem das causas, só os tipos")
    void shouldNeverKeepMessages() {
        RuntimeException cause = new RuntimeException("Key (email)=(fulano@email.com) already exists");
        IllegalStateException error = new IllegalStateException("falha com fulano@email.com", cause);

        String text = StackTraceSanitizer.sanitize(error);

        assertFalse(text.contains("fulano"));
        assertFalse(text.contains("Key (email)"));
        assertTrue(text.startsWith("java.lang.IllegalStateException\n"));
        assertTrue(text.contains("Caused by: java.lang.RuntimeException\n"));
        assertTrue(text.contains("at com.vitta.vittaBackend.errorlog.support.StackTraceSanitizerTest.shouldNeverKeepMessages"));
    }

    @Test
    @DisplayName("Mantém as primeiras linhas e as do Vitta, até o limite por exceção, e conta as omitidas")
    void shouldKeepFirstAndAppFrames() {
        RuntimeException error = new RuntimeException();
        StackTraceElement[] frames = IntStream.range(0, 50)
                .mapToObj(i -> i == 20
                        ? new StackTraceElement("com.vitta.vittaBackend.dose.DoseService", "take", "DoseService.java", 42)
                        : new StackTraceElement("org.lib.Frame" + i, "run", "Frame.java", i))
                .toArray(StackTraceElement[]::new);
        error.setStackTrace(frames);

        String text = StackTraceSanitizer.sanitize(error);

        assertTrue(text.contains("at org.lib.Frame0.run(Frame.java:0)"));
        assertTrue(text.contains("at org.lib.Frame2.run(Frame.java:2)"));
        assertFalse(text.contains("org.lib.Frame3."));
        assertTrue(text.contains("at com.vitta.vittaBackend.dose.DoseService.take(DoseService.java:42)"));
        assertTrue(text.endsWith("... 46 omitidas"));
    }

    @Test
    @DisplayName("Corta o texto no tamanho máximo da coluna")
    void shouldRespectMaxLength() {
        StackTraceElement[] frames = IntStream.range(0, 200)
                .mapToObj(i -> new StackTraceElement("com.vitta.vittaBackend.MuitoLongo" + "x".repeat(150), "m" + i, "F.java", i))
                .toArray(StackTraceElement[]::new);
        RuntimeException error = new RuntimeException();
        Throwable current = error;
        for (int i = 0; i < 6; i++) {
            current.setStackTrace(frames);
            RuntimeException cause = new RuntimeException();
            current.initCause(cause);
            current = cause;
        }

        String text = StackTraceSanitizer.sanitize(error);

        assertEquals(StackTraceSanitizer.MAX_LENGTH, text.length());
        assertTrue(text.endsWith("\n..."));
    }

    @Test
    @DisplayName("Uma cadeia de causas circular não trava")
    void shouldStopOnCircularCauses() {
        RuntimeException first = new RuntimeException();
        RuntimeException second = new RuntimeException(first);
        first.initCause(second);

        String text = StackTraceSanitizer.sanitize(first);

        assertEquals(2, text.split("java.lang.RuntimeException", -1).length - 1);
        assertEquals("java.lang.RuntimeException", StackTraceSanitizer.rootCauseType(first));
    }

    @Test
    @DisplayName("A causa raiz é a última exceção da cadeia")
    void shouldFindRootCause() {
        Exception error = new IllegalStateException(new RuntimeException(new java.net.SocketTimeoutException()));

        assertEquals("java.net.SocketTimeoutException", StackTraceSanitizer.rootCauseType(error));
    }

    @Test
    @DisplayName("A mesma falha gera a mesma impressão digital, mesmo com mensagens diferentes; outra origem ou tipo gera outra")
    void shouldFingerprintSameFailureEqually() {
        String first = StackTraceSanitizer.fingerprint(ErrorSource.REQUEST, failure("mensagem 1"));
        String second = StackTraceSanitizer.fingerprint(ErrorSource.REQUEST, failure("mensagem 2"));

        assertEquals(64, first.length());
        assertEquals(first, second);
        assertNotEquals(first, StackTraceSanitizer.fingerprint(ErrorSource.FILTER, failure("mensagem 1")));
        assertNotEquals(first, StackTraceSanitizer.fingerprint(ErrorSource.REQUEST, new IllegalArgumentException()));
    }

    private static RuntimeException failure(String message) {
        return new IllegalStateException(message);
    }
}
