package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Especie {
    PERRO("Perro"), GATO("Gato"), AVE("Ave"), ROEDOR("Roedor"), OTRO("Otro");

    private final String texto;
}
