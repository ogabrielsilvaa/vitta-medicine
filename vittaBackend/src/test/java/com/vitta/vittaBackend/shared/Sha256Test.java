package com.vitta.vittaBackend.shared;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class Sha256Test {

    @Test
    @DisplayName("Gera o hash padrão em hexadecimal minúsculo")
    void shouldHashKnownValue() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Sha256.hex("abc"));
    }

    @Test
    @DisplayName("Texto com acento é lido como UTF-8")
    void shouldHashTextAsUtf8() {
        assertEquals("4a99557e4033c3539de2eb65472017cad5f9557f7a0625a09f1c3f6e2ba69c4c", Sha256.hex("é"));
    }
}
