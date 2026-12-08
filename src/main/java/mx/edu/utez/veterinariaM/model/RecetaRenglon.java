package mx.edu.utez.veterinariaM.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Un medicamento de la receta: del inventario (producto) o texto libre. El nombre siempre queda copiado. */
@Entity
@Getter
@Setter
public class RecetaRenglon {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Receta receta;

    @ManyToOne
    private Producto producto;

    @Column(nullable = false, length = 150)
    private String medicamento;

    @Column(nullable = false, length = 100)
    private String dosis;

    @Column(nullable = false, length = 100)
    private String frecuencia;

    @Column(nullable = false, length = 100)
    private String duracion;

    @Column(length = 500)
    private String indicaciones;
}
