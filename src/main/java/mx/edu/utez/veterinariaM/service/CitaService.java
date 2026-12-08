package mx.edu.utez.veterinariaM.service;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.*;
import mx.edu.utez.veterinariaM.repository.CitaRepository;
import mx.edu.utez.veterinariaM.repository.MascotaRepository;
import mx.edu.utez.veterinariaM.repository.ServicioRepository;
import mx.edu.utez.veterinariaM.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static mx.edu.utez.veterinariaM.service.UsuarioService.vacio;

@Service
@RequiredArgsConstructor
public class CitaService {
    // Horario de atención: lunes a sábado de 9:00 a 19:00
    public static final LocalTime APERTURA = LocalTime.of(9, 0);
    public static final LocalTime CIERRE = LocalTime.of(19, 0);
    public static final int DIAS_MAXIMOS = 60;
    public static final int MAX_PENDIENTES_CLIENTE = 3;
    private static final List<EstadoCita> PENDIENTES = List.of(EstadoCita.PENDIENTE, EstadoCita.CONFIRMADA);
    private static final DateTimeFormatter FORMATO =
            DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'a las' HH:mm", Locale.forLanguageTag("es-MX"));

    private final CitaRepository citas;
    private final MascotaRepository mascotas;
    private final ServicioRepository servicios;
    private final UsuarioRepository usuarios;
    private final NotificacionService notificacion;

    public List<Servicio> servicios() {
        return servicios.findByActivoTrueOrderByNombre();
    }

    public Cita obtener(Long id, Long clienteId) {
        return citas.findById(id)
                .filter(c -> clienteId == null || c.getMascota().getCliente().getId().equals(clienteId))
                .orElseThrow(() -> new ReglaException("No encontramos esa cita."));
    }

    // ---------- 3.1 Horarios libres (sin traslapes por veterinario) ----------
    public List<LocalTime> horariosLibres(Long vetId, Long servicioId, LocalDate fecha, Long ignorarCitaId) {
        List<LocalTime> libres = new ArrayList<>();
        if (vetId == null || servicioId == null || fecha == null) return libres;
        LocalDate hoy = LocalDate.now();
        if (fecha.isBefore(hoy) || fecha.isAfter(hoy.plusDays(DIAS_MAXIMOS)) || fecha.getDayOfWeek() == DayOfWeek.SUNDAY) return libres;

        int duracion = servicios.findById(servicioId).map(Servicio::getDuracionMin).orElse(30);
        List<Cita> ocupadas = citas.findByVeterinarioIdAndInicioBetweenOrderByInicio(vetId, fecha.atStartOfDay(), fecha.atTime(LocalTime.MAX))
                .stream()
                .filter(c -> c.getEstado().ocupaHorario() && !c.getId().equals(ignorarCitaId))
                .toList();

        for (LocalTime t = APERTURA; !t.plusMinutes(duracion).isAfter(CIERRE); t = t.plusMinutes(15)) {
            LocalDateTime inicio = fecha.atTime(t);
            LocalDateTime fin = inicio.plusMinutes(duracion);
            boolean choca = ocupadas.stream().anyMatch(c -> c.getInicio().isBefore(fin) && c.getFin().isAfter(inicio));
            if (!choca && inicio.isAfter(LocalDateTime.now())) libres.add(t);
        }
        return libres;
    }

    // ---------- 3.1 Agendar y 3.3 Reprogramar ----------
    /** clienteId != null cuando la acción viene del portal del cliente. */
    @Transactional
    public Cita guardar(CitaForm f, Long autorId, Long clienteId) {
        if (f.getMascotaId() == null) throw new ReglaException("mascota", "Elige la mascota.");
        if (f.getServicioId() == null) throw new ReglaException("servicio", "Elige el servicio.");
        if (f.getVetId() == null) throw new ReglaException("veterinario", "Elige el veterinario.");
        if (f.getFecha() == null || vacio(f.getHora())) throw new ReglaException("hora", "Elige uno de los horarios disponibles.");
        if (f.getMotivo() != null && f.getMotivo().length() > 250) throw new ReglaException("motivo", "El motivo admite hasta 250 caracteres.");

        Mascota mascota = mascotaActiva(f.getMascotaId());
        if (clienteId != null && !mascota.getCliente().getId().equals(clienteId)) throw new ReglaException("mascota", "Elige una de tus mascotas.");
        Servicio servicio = servicioActivo(f.getServicioId());
        Usuario vet = bloquearVeterinario(f.getVetId());

        boolean nueva = f.getCitaId() == null;
        Cita cita = nueva ? new Cita() : obtener(f.getCitaId(), clienteId);
        if (nueva && clienteId != null
                && citas.countByMascotaClienteIdAndEstadoInAndInicioAfter(clienteId, PENDIENTES, LocalDateTime.now()) >= MAX_PENDIENTES_CLIENTE) {
            throw new ReglaException("Ya tienes 3 citas pendientes. Cancela una o espera a que pase para agendar otra.");
        }
        if (!nueva) {
            if (!cita.getEstado().esPendiente()) throw new ReglaException("Solo se pueden reprogramar citas pendientes o confirmadas.");
            if (clienteId != null) validarAnticipacion(cita);
        }

        LocalTime hora = leerHora(f.getHora());
        // Se vuelve a revisar con la agenda del veterinario bloqueada: si alguien ganó el horario, se avisa
        if (!horariosLibres(vet.getId(), servicio.getId(), f.getFecha(), f.getCitaId()).contains(hora)) {
            throw new ReglaException("hora", "Ese horario ya no está disponible. Elige otro de la lista.");
        }

        cita.setMascota(mascota);
        cita.setServicio(servicio);
        cita.setVeterinario(vet);
        cita.setInicio(f.getFecha().atTime(hora));
        cita.setFin(cita.getInicio().plusMinutes(servicio.getDuracionMin()));
        cita.setMotivo(vacio(f.getMotivo()) ? null : f.getMotivo().trim());
        cita.setEstado(EstadoCita.PENDIENTE);
        cita.setRetrasada(false);
        if (nueva) cita.setCreadoPor(usuarios.getReferenceById(autorId));
        citas.save(cita);

        notificacion.whatsapp(mascota.getCliente(), (nueva ? "Tu cita quedó agendada: " : "Tu cita se reprogramó: ") + describir(cita));
        return cita;
    }

    // ---------- 3.3 Cancelar ----------
    @Transactional
    public Cita cancelar(Long id, String motivo, Long clienteId) {
        if (vacio(motivo)) throw new ReglaException("motivo", "Escribe el motivo de la cancelación.");
        if (motivo.length() > 250) throw new ReglaException("motivo", "El motivo admite hasta 250 caracteres.");
        Cita c = obtener(id, clienteId);
        if (!c.getEstado().esPendiente()) throw new ReglaException("Solo se pueden cancelar citas pendientes o confirmadas.");
        if (clienteId != null) validarAnticipacion(c);
        c.setEstado(EstadoCita.CANCELADA);
        c.setMotivoCancelacion(motivo.trim());
        notificacion.whatsapp(c.getMascota().getCliente(), "Tu cita se canceló: " + describir(c));
        return c;
    }

    // ---------- 3.2 / 3.4 Cambios de estado (llegada, consulta, atendida...) ----------
    /** vetId != null si lo hace un veterinario: solo sus citas y solo pasar a consulta o atendida. */
    @Transactional
    public Cita cambiarEstado(Long id, EstadoCita nuevo, Long vetId) {
        // ATENDIDA solo se alcanza al registrar la consulta clínica (ver atenderPorConsulta)
        if (nuevo == EstadoCita.ATENDIDA) throw new ReglaException("La cita pasa a atendida al registrar la consulta clínica.");
        Cita c = obtener(id, null);
        if (vetId != null) {
            if (!c.getVeterinario().getId().equals(vetId)) throw new ReglaException("Esa cita no está en tu agenda.");
            if (nuevo != EstadoCita.EN_CONSULTA && nuevo != EstadoCita.ATENDIDA) throw new ReglaException("Esa acción la hace Recepción.");
        }
        if (nuevo == null || !c.getEstado().puedePasarA(nuevo)) {
            throw new ReglaException("Esta cita está " + c.getEstado().getTexto().toLowerCase() + " y no puede cambiar a ese estado.");
        }
        c.setEstado(nuevo);
        if (nuevo == EstadoCita.EN_ESPERA) c.setLlegada(LocalDateTime.now());
        return c;
    }

    /**
     * Lo usa ConsultaService al guardar la consulta: EN_CONSULTA pasa a ATENDIDA y una urgencia que sigue
     * en espera pasa antes por EN_CONSULTA. Respeta las transiciones de EstadoCita. Solo el veterinario de la cita.
     */
    @Transactional
    public Cita atenderPorConsulta(Long id, Long vetId) {
        Cita c = obtener(id, null);
        if (!c.getVeterinario().getId().equals(vetId)) throw new ReglaException("Esa cita no está en tu agenda.");
        if (c.isUrgencia() && c.getEstado() == EstadoCita.EN_ESPERA) c.setEstado(EstadoCita.EN_CONSULTA);
        if (!c.getEstado().puedePasarA(EstadoCita.ATENDIDA)) {
            throw new ReglaException("Esta cita está " + c.getEstado().getTexto().toLowerCase() + ": solo se registra consulta en citas en consulta o en urgencias.");
        }
        c.setEstado(EstadoCita.ATENDIDA);
        return c;
    }

    // ---------- 3.4 Urgencias sin cita ----------
    @Transactional
    public Cita urgencia(CitaForm f, Long autorId) {
        if (f.getMascotaId() == null) throw new ReglaException("mascota", "Elige la mascota.");
        if (f.getServicioId() == null) throw new ReglaException("servicio", "Elige el servicio.");
        if (f.getVetId() == null) throw new ReglaException("veterinario", "Elige el veterinario.");

        LocalDateTime ahora = LocalDateTime.now();
        Servicio servicio = servicioActivo(f.getServicioId());
        Usuario vet = bloquearVeterinario(f.getVetId());

        Cita u = new Cita();
        u.setMascota(mascotaActiva(f.getMascotaId()));
        u.setServicio(servicio);
        u.setVeterinario(vet);
        u.setInicio(ahora);
        u.setFin(ahora.plusMinutes(servicio.getDuracionMin()));
        u.setMotivo(vacio(f.getMotivo()) ? "Urgencia" : f.getMotivo().trim());
        u.setUrgencia(true);
        u.setEstado(EstadoCita.EN_ESPERA);
        u.setLlegada(ahora);
        u.setCreadoPor(usuarios.getReferenceById(autorId));
        citas.save(u);

        // Las citas del día que esperarán más de 30 minutos se marcan y se avisa al cliente
        for (Cita c : citas.findByVeterinarioIdAndInicioBetweenOrderByInicio(vet.getId(), ahora.toLocalDate().atStartOfDay(), ahora.toLocalDate().atTime(LocalTime.MAX))) {
            boolean enFila = c.getEstado().esPendiente() || c.getEstado() == EstadoCita.EN_ESPERA;
            if (!c.isUrgencia() && enFila && !c.isRetrasada() && Duration.between(c.getInicio(), u.getFin()).toMinutes() > 30) {
                c.setRetrasada(true);
                notificacion.whatsapp(c.getMascota().getCliente(),
                        "Tu cita (" + describir(c) + ") podría retrasarse más de 30 minutos por una urgencia. Gracias por tu paciencia.");
            }
        }
        return u;
    }

    // ---------- 3.2 Consultar agenda ----------
    /** vetId != null: solo las citas de ese veterinario. */
    public List<Cita> agenda(LocalDate desde, LocalDate hasta, Long vetId) {
        LocalDateTime a = desde.atStartOfDay();
        LocalDateTime b = hasta.atTime(LocalTime.MAX);
        return vetId == null
                ? citas.findByInicioBetweenOrderByInicio(a, b)
                : citas.findByVeterinarioIdAndInicioBetweenOrderByInicio(vetId, a, b);
    }

    /** Turnos de hoy: urgencias primero, luego por hora de llegada. */
    public List<Cita> filaDeEspera(Long vetId) {
        LocalDate hoy = LocalDate.now();
        return agenda(hoy, hoy, vetId).stream()
                .filter(c -> c.getEstado() == EstadoCita.EN_ESPERA)
                .sorted(Comparator.comparing(Cita::isUrgencia).reversed().thenComparing(Cita::getLlegada))
                .toList();
    }

    public List<Cita> citasDeCliente(Long clienteId) {
        return citas.findByMascotaClienteIdOrderByInicioDesc(clienteId);
    }

    // ---------- apoyo ----------
    private Mascota mascotaActiva(Long id) {
        return mascotas.findById(id)
                .filter(m -> m.isActivo() && m.getCliente().isActivo())
                .orElseThrow(() -> new ReglaException("mascota", "Esa mascota está inactiva o no existe."));
    }

    private Servicio servicioActivo(Long id) {
        return servicios.findById(id).filter(Servicio::isActivo)
                .orElseThrow(() -> new ReglaException("servicio", "Ese servicio no está disponible."));
    }

    private Usuario bloquearVeterinario(Long id) {
        return usuarios.bloquearAgenda(id)
                .filter(u -> u.isActivo() && u.getRol() == Rol.VETERINARIO)
                .orElseThrow(() -> new ReglaException("veterinario", "Ese veterinario no está disponible."));
    }

    private void validarAnticipacion(Cita c) {
        if (c.getInicio().minusHours(2).isBefore(LocalDateTime.now())) {
            throw new ReglaException("Los cambios se hacen con al menos 2 horas de anticipación. Llama a la clínica para ayudarte.");
        }
    }

    private LocalTime leerHora(String hora) {
        try {
            return LocalTime.parse(hora);
        } catch (DateTimeParseException e) {
            throw new ReglaException("hora", "Elige uno de los horarios disponibles.");
        }
    }

    private String describir(Cita c) {
        return c.getMascota().getNombre() + ", " + c.getServicio().getNombre() + ", " + c.getInicio().format(FORMATO)
                + " con " + c.getVeterinario().getNombre() + " " + c.getVeterinario().getApellidos() + ".";
    }
}
