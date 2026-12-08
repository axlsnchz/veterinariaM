package mx.edu.utez.veterinariaM.service;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.*;
import mx.edu.utez.veterinariaM.repository.CargoPendienteRepository;
import mx.edu.utez.veterinariaM.repository.ConsultaRepository;
import mx.edu.utez.veterinariaM.repository.NotaCorreccionRepository;
import mx.edu.utez.veterinariaM.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 4.2 Registro de consulta clínica y notas de corrección (solo VETERINARIO). */
@Service
@Transactional
@RequiredArgsConstructor
public class ConsultaService {
    // Validación dura: fuera de estos límites no se permite guardar
    public static final BigDecimal PESO_MIN = new BigDecimal("0.05");
    public static final BigDecimal PESO_MAX = new BigDecimal("150.00");
    public static final BigDecimal TEMP_MIN = new BigDecimal("30.0");
    public static final BigDecimal TEMP_MAX = new BigDecimal("45.0");
    public static final int FC_MIN = 20;
    public static final int FC_MAX = 400;
    public static final int FR_MIN = 5;
    public static final int FR_MAX = 150;

    // Valores de referencia de temperatura normal (°C) por especie; fuera de rango solo dispara alerta visible
    public static final BigDecimal TEMP_REF_PERRO_GATO_MIN = new BigDecimal("37.5");
    public static final BigDecimal TEMP_REF_PERRO_GATO_MAX = new BigDecimal("39.5");
    public static final BigDecimal TEMP_REF_AVE_MIN = new BigDecimal("40.0");
    public static final BigDecimal TEMP_REF_AVE_MAX = new BigDecimal("42.0");
    public static final BigDecimal TEMP_REF_ROEDOR_MIN = new BigDecimal("36.0");
    public static final BigDecimal TEMP_REF_ROEDOR_MAX = new BigDecimal("39.0");
    public static final BigDecimal TEMP_REF_OTRO_MIN = new BigDecimal("37.0");
    public static final BigDecimal TEMP_REF_OTRO_MAX = new BigDecimal("40.0");

    private final ConsultaRepository consultas;
    private final NotaCorreccionRepository notas;
    private final CargoPendienteRepository cargos;
    private final UsuarioRepository usuarios;
    private final CitaService citas;

    @Transactional(readOnly = true)
    public Consulta obtener(Long id) {
        return consultas.findById(id).orElseThrow(() -> new ReglaException("Esa consulta no existe."));
    }

    @Transactional(readOnly = true)
    public Consulta porCita(Long citaId) {
        return consultas.findByCitaId(citaId).orElse(null);
    }

    /** Verifica que la cita esté lista para registrar consulta antes de abrir el formulario. */
    @Transactional(readOnly = true)
    public Cita validarCitaParaConsulta(Long citaId, Long vetId) {
        Cita c = citas.obtener(citaId, null);
        if (!c.getVeterinario().getId().equals(vetId)) {
            throw new ReglaException("Esa cita no está en tu agenda.");
        }
        if (consultas.existsByCitaId(citaId)) {
            throw new ReglaException("Esa cita ya tiene una consulta registrada.");
        }
        boolean valida = c.getEstado() == EstadoCita.EN_CONSULTA
                || (c.isUrgencia() && c.getEstado() == EstadoCita.EN_ESPERA);
        if (!valida) {
            throw new ReglaException("Solo se registra consulta en citas en consulta o en urgencias.");
        }
        return c;
    }

    /** Indica si el veterinario puede agregar recetas o vacunas a esta consulta (es autor y la cita no se ha cobrado). */
    @Transactional(readOnly = true)
    public boolean puedeAgregarActos(Consulta c, Long vetId) {
        return c.getVeterinario().getId().equals(vetId)
                && !cargos.existsByCitaIdAndEstado(c.getCita().getId(), EstadoCargo.COBRADO);
    }

    public Consulta registrar(ConsultaForm f, Long vetId) {
        if (f.getCitaId() == null) throw new ReglaException("Elige una cita para registrar la consulta.");
        if (consultas.existsByCitaId(f.getCitaId())) {
            throw new ReglaException("Esa cita ya tiene una consulta registrada.");
        }

        BigDecimal peso = decimal(f.getPeso(), "peso", "El peso", 2);
        if (peso.compareTo(PESO_MIN) < 0 || peso.compareTo(PESO_MAX) > 0) {
            throw new ReglaException("peso", "El peso debe estar entre 0.05 y 150 kg.");
        }
        BigDecimal temp = decimal(f.getTemperatura(), "temperatura", "La temperatura", 1);
        if (temp.compareTo(TEMP_MIN) < 0 || temp.compareTo(TEMP_MAX) > 0) {
            throw new ReglaException("temperatura", "La temperatura debe estar entre 30 y 45 °C.");
        }
        int fc = entero(f.getFrecuenciaCardiaca(), "frecuenciaCardiaca", "La frecuencia cardiaca");
        if (fc < FC_MIN || fc > FC_MAX) {
            throw new ReglaException("frecuenciaCardiaca", "La frecuencia cardiaca debe estar entre 20 y 400 lpm.");
        }
        int fr = entero(f.getFrecuenciaRespiratoria(), "frecuenciaRespiratoria", "La frecuencia respiratoria");
        if (fr < FR_MIN || fr > FR_MAX) {
            throw new ReglaException("frecuenciaRespiratoria", "La frecuencia respiratoria debe estar entre 5 y 150 rpm.");
        }

        String motivo = textoObligatorio(f.getMotivo(), "motivo", "El motivo de consulta", 500);
        String diagnostico = textoObligatorio(f.getDiagnostico(), "diagnostico", "El diagnóstico", 1000);
        String tratamiento = textoObligatorio(f.getTratamiento(), "tratamiento", "El tratamiento", 1000);
        String notasInternas = textoOpcional(f.getNotasInternas(), "notasInternas", "Las notas internas", 1000);

        // Pasa la cita a ATENDIDA respetando EstadoCita (y urgencias EN_ESPERA -> EN_CONSULTA -> ATENDIDA)
        Cita cita = citas.atenderPorConsulta(f.getCitaId(), vetId);
        Usuario vet = usuarios.getReferenceById(vetId);
        LocalDateTime ahora = LocalDateTime.now();

        Consulta consulta = new Consulta();
        consulta.setCita(cita);
        consulta.setMascota(cita.getMascota());
        consulta.setVeterinario(vet);
        consulta.setFecha(ahora);
        consulta.setPeso(peso);
        consulta.setTemperatura(temp);
        consulta.setFrecuenciaCardiaca(fc);
        consulta.setFrecuenciaRespiratoria(fr);
        consulta.setMotivo(motivo);
        consulta.setDiagnostico(diagnostico);
        consulta.setTratamiento(tratamiento);
        consulta.setNotasInternas(notasInternas);
        consulta.setTemperaturaFueraDeRango(estaFueraDeRango(cita.getMascota().getEspecie(), temp));
        consulta.setCreadoPor(vet);
        consulta.setCreadoEn(ahora);
        consultas.save(consulta);

        // Envía el servicio de la cita a cobro pendiente copiando precio vigente
        Servicio servicio = cita.getServicio();
        CargoPendiente cargo = new CargoPendiente();
        cargo.setCita(cita);
        cargo.setMascota(cita.getMascota());
        cargo.setServicio(servicio);
        cargo.setDescripcion(servicio.getNombre());
        cargo.setCantidad(1);
        cargo.setPrecioUnitario(servicio.getPrecio() != null ? servicio.getPrecio() : BigDecimal.ZERO);
        cargo.setAplicaIva(servicio.isAplicaIva());
        cargo.setEstado(EstadoCargo.PENDIENTE);
        cargo.setCreadoPor(vet);
        cargo.setCreadoEn(ahora);
        cargos.save(cargo);

        return consulta;
    }

    /** Las consultas no se editan ni se borran: solo admiten notas de corrección del veterinario autor. */
    public NotaCorreccion agregarNota(Long consultaId, String texto, Long vetId) {
        Consulta c = obtener(consultaId);
        if (!c.getVeterinario().getId().equals(vetId)) {
            throw new ReglaException("Solo el veterinario que registró esta consulta puede agregar notas de corrección.");
        }
        String limpio = textoObligatorio(texto, "nota", "La nota de corrección", 1000);
        NotaCorreccion n = new NotaCorreccion();
        n.setConsulta(c);
        n.setTexto(limpio);
        n.setAutor(usuarios.getReferenceById(vetId));
        n.setFecha(LocalDateTime.now());
        return notas.save(n);
    }

    public static boolean estaFueraDeRango(Especie especie, BigDecimal temp) {
        BigDecimal min;
        BigDecimal max;
        if (especie == null) {
            min = TEMP_REF_OTRO_MIN;
            max = TEMP_REF_OTRO_MAX;
        } else {
            switch (especie) {
                case PERRO, GATO -> { min = TEMP_REF_PERRO_GATO_MIN; max = TEMP_REF_PERRO_GATO_MAX; }
                case AVE -> { min = TEMP_REF_AVE_MIN; max = TEMP_REF_AVE_MAX; }
                case ROEDOR -> { min = TEMP_REF_ROEDOR_MIN; max = TEMP_REF_ROEDOR_MAX; }
                default -> { min = TEMP_REF_OTRO_MIN; max = TEMP_REF_OTRO_MAX; }
            }
        }
        return temp.compareTo(min) < 0 || temp.compareTo(max) > 0;
    }

    public static String rangoTemperaturaTexto(Especie especie) {
        if (especie == null) return "37.0–40.0 °C";
        return switch (especie) {
            case PERRO, GATO -> "37.5–39.5 °C";
            case AVE -> "40.0–42.0 °C";
            case ROEDOR -> "36.0–39.0 °C";
            default -> "37.0–40.0 °C";
        };
    }

    private static BigDecimal decimal(String texto, String campo, String etiqueta, int escala) {
        String t = texto == null ? "" : texto.trim();
        if (t.isEmpty()) throw new ReglaException(campo, etiqueta + " es obligatorio" + (etiqueta.startsWith("La ") ? "a." : "."));
        if (!t.matches("\\d{1,5}(\\.\\d{1," + escala + "})?")) {
            throw new ReglaException(campo, etiqueta + " debe ser un número positivo con máximo " + escala + (escala == 1 ? " decimal." : " decimales."));
        }
        return new BigDecimal(t).setScale(escala);
    }

    private static int entero(String texto, String campo, String etiqueta) {
        String t = texto == null ? "" : texto.trim();
        if (t.isEmpty()) throw new ReglaException(campo, etiqueta + " es obligatoria.");
        if (!t.matches("\\d{1,4}")) throw new ReglaException(campo, etiqueta + " debe ser un número entero positivo.");
        return Integer.parseInt(t);
    }

    private static String textoObligatorio(String texto, String campo, String etiqueta, int max) {
        String t = texto == null ? "" : texto.trim();
        if (t.isEmpty()) throw new ReglaException(campo, etiqueta + " es obligatorio" + (etiqueta.startsWith("La ") ? "a." : "."));
        if (t.length() > max) throw new ReglaException(campo, etiqueta + " admite hasta " + max + " caracteres.");
        return t;
    }

    private static String textoOpcional(String texto, String campo, String etiqueta, int max) {
        if (texto == null || texto.isBlank()) return null;
        String t = texto.trim();
        if (t.length() > max) throw new ReglaException(campo, etiqueta + " admite hasta " + max + " caracteres.");
        return t;
    }
}
