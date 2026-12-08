package mx.edu.utez.veterinariaM.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
public class Cliente {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String nombre;

    @Column(nullable = false, length = 80)
    private String apellidos;

    @Column(nullable = false, unique = true, length = 10)
    private String telefono;

    @Column(length = 120)
    private String correo;

    @Column(length = 250)
    private String direccion;

    private boolean aceptaWhatsapp;

    private boolean activo = true;

    /** Acceso al portal; solo existe si se capturó correo. */
    @OneToOne
    private Usuario usuario;

    @OneToMany(mappedBy = "cliente")
    @OrderBy("nombre")
    private List<Mascota> mascotas = new ArrayList<>();

    public String getNombreCompleto() {
        return nombre + " " + apellidos;
    }
}
