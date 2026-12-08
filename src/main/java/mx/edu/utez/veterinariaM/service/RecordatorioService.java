package mx.edu.utez.veterinariaM.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.edu.utez.veterinariaM.model.*;
import mx.edu.utez.veterinariaM.repository.CitaRepository;
import mx.edu.utez.veterinariaM.repository.RecordatorioRepository;
import mx.edu.utez.veterinariaM.repository.UsuarioRepository;
import mx.edu.utez.veterinariaM.repository.VacunacionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Módulo 7: Recordatorios automáticos (8:00 AM) y seguimiento telefónico. */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class RecordatorioService {
    public static final int POR_PAGINA = 10;
    public static final int HORAS_SEGUIMIENTO = 4;
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final RecordatorioRepository recordatorios;
    private final CitaRepository citas;
    private final VacunacionRepository vacunaciones;
    private final UsuarioRepository usuarios;
    private final NotificacionService notificacion;

    /** 7.1 Tarea diaria a las 8:00 AM (America/Mexico_City). */
    @Scheduled(cron = "0 0 8 * * *", zone = "America/Mexico_City")
    public void tareaDiaria() {
        int enviados = ejecutarAhora();
        log.info("[RECORDATORIOS] Tarea diaria completada. Envíos registrados: {}", enviados);
    }

    /** Envía recordatorios pendientes de citas (próximas 24h) y vacunas (próximos 7 días) sin duplicar. */
    public int ejecutarAhora() {
        LocalDateTime ahora = LocalDateTime.now();
        int total = 0;

        // 1) Citas pendientes dentro de las próximas 24 horas
        List<Cita> proximasCitas = citas.findByInicioBetweenOrderByInicio(ahora, ahora.plusHours(24));
        for (Cita c : proximasCitas) {
            if (c.getEstado() != EstadoCita.PENDIENTE) continue;
            Cliente cli = c.getMascota().getCliente();
            if (!cli.isAceptaWhatsapp() || recordatorios.existsByCitaId(c.getId())) continue;

            String msg = "Recordatorio: " + c.getMascota().getNombre() + " tiene cita de " + c.getServicio().getNombre()
                    + " el " + c.getInicio().format(FECHA_HORA) + ". Responde CONFIRMAR o REPROGRAMAR.";
            total += enviar(TipoRecordatorio.CITA_24H, c, null, cli, msg);
        }

        // 2) Vacunas / desparasitaciones con próxima dosis dentro de 7 días
        LocalDate hoy = LocalDate.now();
        List<Vacunacion> proximasVacunas = vacunaciones.findByProximaDosisBetween(hoy, hoy.plusDays(7));
        for (Vacunacion v : proximasVacunas) {
            Cliente cli = v.getMascota().getCliente();
            if (!cli.isAceptaWhatsapp() || recordatorios.existsByVacunacionId(v.getId())) continue;

            String msg = "Recordatorio de cartilla: a " + v.getMascota().getNombre() + " le toca refuerzo de "
                    + v.getNombreProducto() + " el " + v.getProximaDosis().format(FECHA) + ". Agenda tu cita en la clínica.";
            total += enviar(TipoRecordatorio.VACUNA_7D, null, v, cli, msg);
        }
        return total;
    }

    private int enviar(TipoRecordatorio tipo, Cita cita, Vacunacion vac, Cliente cli, String msg) {
        Recordatorio r = new Recordatorio();
        r.setTipo(tipo);
        r.setCita(cita);
        r.setVacunacion(vac);
        r.setCliente(cli);
        r.setMensaje(msg);
        r.setFechaEnvio(LocalDateTime.now());
        try {
            notificacion.whatsapp(cli, msg);
            r.setEstado(EstadoRecordatorio.ENVIADO);
        } catch (Exception e) {
            log.warn("Error enviando recordatorio a {}: {}", cli.getTelefono(), e.getMessage());
            r.setEstado(EstadoRecordatorio.FALLIDO);
        }
        recordatorios.save(r);
        return 1;
    }

    @Transactional(readOnly = true)
    public Page<Recordatorio> listarTodos(int pagina) {
        return recordatorios.findAllByOrderByFechaEnvioDescIdDesc(PageRequest.of(Math.max(pagina, 0), POR_PAGINA));
    }

    /** 7.1 Simulación de respuesta del cliente (solo ADMIN, para demostración sin WhatsApp real). */
    public Recordatorio simularRespuesta(Long id, EstadoRecordatorio respuesta) {
        if (respuesta != EstadoRecordatorio.CONFIRMADO && respuesta != EstadoRecordatorio.REPROGRAMAR
                && respuesta != EstadoRecordatorio.FALLIDO) {
            throw new ReglaException("Respuesta simulada no válida.");
        }
        Recordatorio r = recordatorios.findById(id).orElseThrow(() -> new ReglaException("Ese recordatorio no existe."));
        r.setEstado(respuesta);
        if (respuesta == EstadoRecordatorio.FALLIDO) {
            r.setResultadoLlamada(null);
        }
        if (respuesta == EstadoRecordatorio.CONFIRMADO && r.getCita() != null
                && r.getCita().getEstado() == EstadoCita.PENDIENTE) {
            r.getCita().setEstado(EstadoCita.CONFIRMADA);
        }
        return recordatorios.save(r);
    }

    /** 7.2 Lista de seguimiento para RECEPCIONISTA: FALLIDOS o citas sin confirmar 4h después del envío. */
    @Transactional(readOnly = true)
    public List<Recordatorio> pendientesSeguimiento() {
        return recordatorios.pendientesSeguimiento(LocalDateTime.now().minusHours(HORAS_SEGUIMIENTO));
    }

    /** 7.2 Registra el resultado de la llamada telefónica de Recepción. */
    public Recordatorio registrarLlamada(Long id, ResultadoLlamada resultado, String nota, Long usuarioId) {
        if (resultado == null) throw new ReglaException("Elige el resultado de la llamada.");
        Recordatorio r = recordatorios.findById(id).orElseThrow(() -> new ReglaException("Ese recordatorio no existe."));
        String n = nota == null || nota.isBlank() ? null : nota.trim();
        if (n != null && n.length() > 250) throw new ReglaException("La nota admite hasta 250 caracteres.");

        r.setResultadoLlamada(resultado);
        r.setNotaLlamada(n);
        r.setSeguimientoPor(usuarios.getReferenceById(usuarioId));
        r.setSeguimientoEn(LocalDateTime.now());

        if (resultado == ResultadoLlamada.CONFIRMO) {
            r.setEstado(EstadoRecordatorio.CONFIRMADO);
            if (r.getCita() != null && r.getCita().getEstado() == EstadoCita.PENDIENTE) {
                r.getCita().setEstado(EstadoCita.CONFIRMADA);
            }
        } else if (resultado == ResultadoLlamada.REPROGRAMO) {
            r.setEstado(EstadoRecordatorio.REPROGRAMAR);
        } else if (resultado == ResultadoLlamada.CANCELO) {
            if (r.getCita() != null && r.getCita().getEstado().esPendiente()) {
                r.getCita().setEstado(EstadoCita.CANCELADA);
                r.getCita().setMotivoCancelacion(n != null ? n : "Cancelada en seguimiento telefónico");
            }
        }
        return recordatorios.save(r);
    }
}
