package com.vitta.vittaBackend.errorlog.enums;

/** Onde o erro foi capturado; define o nível gravado. */
public enum ErrorSource {
    /** 500 tratado pelo {@code GlobalExceptionHandler}. */
    REQUEST(ErrorLevel.ERROR),
    /** Exceção que escapou dos filtros, sem passar pelo handler. */
    FILTER(ErrorLevel.ERROR),
    /** Falha tolerada da retenção de 12 meses no login ou na renovação. */
    RETENTION(ErrorLevel.WARN),
    /** Falha tolerada ao excluir uma foto do Cloudinary. */
    PHOTO_DELETE(ErrorLevel.WARN);

    private final ErrorLevel level;

    ErrorSource(ErrorLevel level) {
        this.level = level;
    }

    public ErrorLevel getLevel() {
        return level;
    }
}
