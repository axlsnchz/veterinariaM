package mx.edu.utez.veterinariaM.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
public class Usuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String nombre;

    @Column(nullable = false, length = 80)
    private String apellidos;

    @Column(nullable = false, unique = true, length = 120)
    private String correo;

    @Column(length = 10)
    private String telefono;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Rol rol;

    private boolean activo = true;

    /** Cédula profesional (7 u 8 dígitos). Solo la capturan los veterinarios; se exige al emitir recetas. */
    @Column(length = 8)
    private String cedulaProfesional;

    private String passwordHash;

    // Bloqueo por intentos fallidos
    private int intentosFallidos;
    private LocalDateTime bloqueadoHasta;

    // Enlace para crear o restablecer contraseña (un solo uso, 30 min)
    @Column(unique = true, length = 40)
    private String token;
    private LocalDateTime tokenExpira;
}
