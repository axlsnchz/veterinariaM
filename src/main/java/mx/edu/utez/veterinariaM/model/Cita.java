package mx.edu.utez.veterinariaM.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@Table(indexes = @Index(columnList = "veterinario_id, inicio"))
public class Cita {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Mascota mascota;

    @ManyToOne(optional = false)
    private Servicio servicio;

    @ManyToOne(optional = false)
    private Usuario veterinario;

    @Column(nullable = false)
    private LocalDateTime inicio;

    @Column(nullable = false)
    private LocalDateTime fin;

    @Column(length = 250)
    private String motivo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoCita estado = EstadoCita.PENDIENTE;

    @Column(length = 250)
    private String motivoCancelacion;

    private LocalDateTime llegada;

    private boolean urgencia;

    /** Se avisó al cliente que su cita se retrasa más de 30 min. */
    private boolean retrasada;

    @ManyToOne
    private Usuario creadoPor;

    private LocalDateTime creadoEn = LocalDateTime.now();
}
