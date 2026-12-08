package mx.edu.utez.veterinariaM.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Consulta clínica de una cita. No se edita ni se borra: solo admite notas de corrección.
 * Por eso no hay setters públicos usados fuera de ConsultaService.
 */
@Entity
@Getter
@Setter
@Table(indexes = @Index(columnList = "mascota_id, fecha"))
public class Consulta {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Una sola consulta por cita. */
    @OneToOne(optional = false)
    @JoinColumn(unique = true)
    private Cita cita;

    @ManyToOne(optional = false)
    private Mascota mascota;

    @ManyToOne(optional = false)
    private Usuario veterinario;

    @Column(nullable = false)
    private LocalDateTime fecha = LocalDateTime.now();

    /** Kilogramos, 0.05 a 150. */
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal peso;

    /** Grados centígrados, 30 a 45. */
    @Column(nullable = false, precision = 3, scale = 1)
    private BigDecimal temperatura;

    /** Latidos por minuto. */
    private int frecuenciaCardiaca;

    /** Respiraciones por minuto. */
    private int frecuenciaRespiratoria;

    @Column(nullable = false, length = 500)
    private String motivo;

    @Column(nullable = false, length = 1000)
    private String diagnostico;

    @Column(nullable = false, length = 1000)
    private String tratamiento;

    @Column(length = 1000)
    private String notasInternas;

    /** Temperatura fuera del rango de referencia de la especie (se avisa, no impide guardar). */
    private boolean temperaturaFueraDeRango;

    @ManyToOne(optional = false)
    private Usuario creadoPor;

    @Column(nullable = false)
    private LocalDateTime creadoEn = LocalDateTime.now();

    @OneToMany(mappedBy = "consulta")
    @OrderBy("fecha ASC, id ASC")
    private List<NotaCorreccion> correcciones = new ArrayList<>();

    @OneToMany(mappedBy = "consulta")
    @OrderBy("id ASC")
    private List<Receta> recetas = new ArrayList<>();

    @OneToMany(mappedBy = "consulta")
    @OrderBy("id ASC")
    private List<Vacunacion> vacunaciones = new ArrayList<>();
}
