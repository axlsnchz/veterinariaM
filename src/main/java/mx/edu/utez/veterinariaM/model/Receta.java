package mx.edu.utez.veterinariaM.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Receta digital ligada a una consulta. Los datos del veterinario se copian al emitirla. */
@Entity
@Getter
@Setter
public class Receta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Consulta consulta;

    @Column(nullable = false, length = 150)
    private String veterinarioNombre;

    @Column(nullable = false, length = 8)
    private String cedulaProfesional;

    @OneToMany(mappedBy = "receta", cascade = CascadeType.PERSIST)
    @OrderBy("id ASC")
    private List<RecetaRenglon> renglones = new ArrayList<>();

    @ManyToOne(optional = false)
    private Usuario creadoPor;

    @Column(nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    public String getFolio() {
        return id == null ? "" : String.format("REC-%05d", id);
    }
}
