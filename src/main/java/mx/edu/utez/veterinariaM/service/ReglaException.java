package mx.edu.utez.veterinariaM.service;

import lombok.Getter;

/** Error de negocio con un mensaje claro para el usuario. "campo" indica junto a qué input mostrarlo. */
@Getter
public class ReglaException extends RuntimeException {
    private final String campo;

    public ReglaException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    public ReglaException(String mensaje) {
        this(null, mensaje);
    }
}
