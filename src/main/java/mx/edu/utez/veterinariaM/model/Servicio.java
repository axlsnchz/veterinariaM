package mx.edu.utez.veterinariaM.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
public class Servicio {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String nombre;

    /** Duración de la cita en minutos (consulta 30, vacuna 15, cirugía 120...). */
    private int duracionMin;

    /** Precio vigente (> 0). El ticket de Caja copiará este valor al cobrar, así que cambiarlo no altera tickets pasados. */
    @Column(precision = 10, scale = 2)
    private BigDecimal precio;

    private boolean aplicaIva = true;

    private boolean activo = true;

    @ManyToOne
    private Usuario creadoPor;
    private LocalDateTime creadoEn;
    @ManyToOne
    private Usuario modificadoPor;
    private LocalDateTime modificadoEn;
}