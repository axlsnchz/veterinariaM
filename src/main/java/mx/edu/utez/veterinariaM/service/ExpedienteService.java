package mx.edu.utez.veterinariaM.service;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.Consulta;
import mx.edu.utez.veterinariaM.model.Mascota;
import mx.edu.utez.veterinariaM.model.Rol;
import mx.edu.utez.veterinariaM.model.Vacunacion;
import mx.edu.utez.veterinariaM.repository.ConsultaRepository;
import mx.edu.utez.veterinariaM.repository.MascotaRepository;
import mx.edu.utez.veterinariaM.repository.VacunacionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 4.1 Consulta del expediente clínico. Filtra la información clínica en el servidor según el rol. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ExpedienteService {
    public static final int POR_PAGINA = 10;

    private final MascotaRepository mascotas;
    private final ConsultaRepository consultas;
    private final VacunacionRepository vacunaciones;

    @Getter
    @AllArgsConstructor
    public static class ExpedienteDatos {
        private final Mascota mascota;
        private final boolean clinicoVisible;
        private final Page<Consulta> consultas;
        private final GraficaPeso graficaPeso;
        private final List<Vacunacion> vacunaciones;
    }

    public ExpedienteDatos cargar(Long mascotaId, Rol rol, int pagina) {
        Mascota m = mascotas.findById(mascotaId)
                .orElseThrow(() -> new ReglaException("No encontramos esa mascota."));
        List<Vacunacion> cartilla = vacunaciones.findByMascotaIdOrderByFechaAplicacionDescIdDesc(mascotaId);
        // RECEPCIONISTA solo recibe datos generales y cartilla; el historial clínico no se consulta ni se envía a la vista
        if (rol != Rol.VETERINARIO) {
            return new ExpedienteDatos(m, false, Page.empty(), new GraficaPeso(), cartilla);
        }
        Page<Consulta> hist = consultas.findByMascotaIdOrderByFechaDescIdDesc(mascotaId,
                PageRequest.of(Math.max(pagina, 0), POR_PAGINA));
        GraficaPeso grafica = GraficaPeso.desde(consultas.findTop30ByMascotaIdOrderByFechaDesc(mascotaId));
        return new ExpedienteDatos(m, true, hist, grafica, cartilla);
    }
}
