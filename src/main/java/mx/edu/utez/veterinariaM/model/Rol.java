package mx.edu.utez.veterinariaM.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Rol {
    ADMIN("Administrador"), RECEPCIONISTA("Recepcionista"), VETERINARIO("Veterinario"), CLIENTE("Cliente");

    private final String texto;
}
