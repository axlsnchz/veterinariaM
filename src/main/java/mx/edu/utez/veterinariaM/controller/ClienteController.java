package mx.edu.utez.veterinariaM.controller;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.Cita;
import mx.edu.utez.veterinariaM.model.Cliente;
import mx.edu.utez.veterinariaM.model.Especie;
import mx.edu.utez.veterinariaM.model.Mascota;
import mx.edu.utez.veterinariaM.service.CitaService;
import mx.edu.utez.veterinariaM.service.ClienteService;
import mx.edu.utez.veterinariaM.service.ReglaException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;

@Controller
@RequiredArgsConstructor
public class ClienteController {
    private final ClienteService clientes;
    private final CitaService citas;

    // ---------- Clientes ----------
    @GetMapping("/clientes")
    public String lista(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") int pagina, Model model) {
        model.addAttribute("pagina", clientes.buscar(q, pagina));
        model.addAttribute("q", q);
        return "clientes/lista";
    }

    @GetMapping("/clientes/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("cliente", new Cliente());
        return "clientes/form";
    }

    @GetMapping("/clientes/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("cliente", clientes.obtener(id));
        return "clientes/form";
    }

    @PostMapping("/clientes/guardar")
    public String guardar(@ModelAttribute("cliente") Cliente datos, Model model, RedirectAttributes ra) {
        boolean nuevo = datos.getId() == null;
        try {
            Cliente c = clientes.guardar(datos);
            String acceso = nuevo && c.getUsuario() != null ? " Le enviamos un correo para activar su portal." : "";
            ra.addFlashAttribute("ok", (nuevo ? "Cliente registrado." : "Cambios guardados.") + acceso);
            return "redirect:/clientes/" + c.getId();
        } catch (ReglaException e) {
            if (!nuevo) datos.setUsuario(clientes.obtener(datos.getId()).getUsuario());
            model.addAttribute("error", e.getMessage());
            model.addAttribute("campoError", e.getCampo());
            return "clientes/form";
        }
    }

    @GetMapping("/clientes/{id}")
    public String detalle(@PathVariable Long id, Model model) {
        model.addAttribute("cliente", clientes.obtener(id));
        LocalDateTime ahora = LocalDateTime.now();
        model.addAttribute("proximas", citas.citasDeCliente(id).stream()
                .filter(c -> c.getEstado().esPendiente() && c.getInicio().isAfter(ahora))
                .sorted(Comparator.comparing(Cita::getInicio)).toList());
        model.addAttribute("hoy", LocalDate.now());
        return "clientes/detalle";
    }

    @PostMapping("/clientes/{id}/estado")
    public String estado(@PathVariable Long id, RedirectAttributes ra) {
        Cliente c = clientes.cambiarEstado(id);
        ra.addFlashAttribute("ok", c.isActivo() ? "Cliente reactivado." : "Cliente deshabilitado. Su historial se conserva.");
        return "redirect:/clientes/" + id;
    }

    // ---------- Mascotas ----------
    @GetMapping("/clientes/{id}/mascotas/nueva")
    public String nuevaMascota(@PathVariable Long id, Model model) {
        model.addAttribute("mascota", new Mascota());
        model.addAttribute("cliente", clientes.obtener(id));
        model.addAttribute("especies", Especie.values());
        return "mascotas/form";
    }

    @GetMapping("/mascotas/{id}/editar")
    public String editarMascota(@PathVariable Long id, Model model) {
        Mascota m = clientes.mascota(id);
        model.addAttribute("mascota", m);
        model.addAttribute("cliente", m.getCliente());
        model.addAttribute("especies", Especie.values());
        return "mascotas/form";
    }

    @PostMapping("/mascotas/guardar")
    public String guardarMascota(@ModelAttribute("mascota") Mascota datos, @RequestParam Long clienteId,
                                 @RequestParam(required = false) MultipartFile archivoFoto, Model model, RedirectAttributes ra) {
        try {
            Mascota m = clientes.guardarMascota(datos, clienteId, archivoFoto);
            ra.addFlashAttribute("ok", m.getNombre() + " quedó guardado con el ID " + m.getCodigo() + ".");
            return "redirect:/clientes/" + clienteId;
        } catch (ReglaException e) {
            model.addAttribute("cliente", clientes.obtener(clienteId));
            model.addAttribute("especies", Especie.values());
            model.addAttribute("error", e.getMessage());
            model.addAttribute("campoError", e.getCampo());
            return "mascotas/form";
        }
    }

    @PostMapping("/mascotas/{id}/estado")
    public String estadoMascota(@PathVariable Long id,
                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaBaja,
                                RedirectAttributes ra) {
        Mascota m = clientes.mascota(id);
        try {
            m = clientes.cambiarEstadoMascota(id, fechaBaja);
            ra.addFlashAttribute("ok", m.isActivo() ? m.getNombre() + " está activo otra vez." : m.getNombre() + " quedó dado de baja.");
        } catch (ReglaException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/clientes/" + m.getCliente().getId();
    }

    @GetMapping("/mascotas/{id}/foto")
    @ResponseBody
    public ResponseEntity<byte[]> foto(@PathVariable Long id) {
        Mascota m = clientes.mascota(id);
        if (!m.isTieneFoto()) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(m.getFotoTipo())).body(m.getFoto());
    }
}
