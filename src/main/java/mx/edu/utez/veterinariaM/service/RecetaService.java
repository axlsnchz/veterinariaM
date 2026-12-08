package mx.edu.utez.veterinariaM.service;

import lombok.RequiredArgsConstructor;
import mx.edu.utez.veterinariaM.model.*;
import mx.edu.utez.veterinariaM.repository.CargoPendienteRepository;
import mx.edu.utez.veterinariaM.repository.ProductoRepository;
import mx.edu.utez.veterinariaM.repository.RecetaRepository;
import mx.edu.utez.veterinariaM.repository.UsuarioRepository;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** 4.3 Receta digital y generación de PDF (OpenPDF 2.0.3, compatible con Java 21). */
@Service
@Transactional
@RequiredArgsConstructor
public class RecetaService {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final RecetaRepository recetas;
    private final ConsultaService consultas;
    private final CargoPendienteRepository cargos;
    private final ProductoRepository productos;
    private final UsuarioRepository usuarios;

    @Transactional(readOnly = true)
    public Receta obtener(Long id) {
        return recetas.findById(id).orElseThrow(() -> new ReglaException("Esa receta no existe."));
    }

    @Transactional(readOnly = true)
    public List<Producto> medicamentosActivos() {
        return productos.findByActivoTrueAndCategoriaInOrderByNombre(
                List.of(CategoriaProducto.MEDICAMENTO, CategoriaProducto.VACUNA));
    }

    public Receta emitir(RecetaForm f, Long vetId) {
        if (f.getConsultaId() == null) throw new ReglaException("Elige la consulta para emitir la receta.");
        Consulta c = consultas.obtener(f.getConsultaId());
        if (!c.getVeterinario().getId().equals(vetId)) {
            throw new ReglaException("Solo el veterinario que atendió esta consulta puede emitir su receta.");
        }
        if (cargos.existsByCitaIdAndEstado(c.getCita().getId(), EstadoCargo.COBRADO)) {
            throw new ReglaException("Esta cita ya fue cobrada; ya no se pueden agregar recetas.");
        }
        Usuario vet = usuarios.findById(vetId).orElseThrow(() -> new ReglaException("Usuario no encontrado."));
        if (vet.getCedulaProfesional() == null || vet.getCedulaProfesional().isBlank()) {
            throw new ReglaException("No tienes cédula profesional registrada. Pide al administrador que la capture en Configuración > Usuarios.");
        }

        List<RecetaRenglon> renglones = new ArrayList<>();
        List<RenglonForm> entrada = f.getRenglones() == null ? List.of() : f.getRenglones();
        int num = 0;
        for (RenglonForm rf : entrada) {
            final int fila = ++num;
            if (rf == null || rf.isVacio()) continue;
            RecetaRenglon r = new RecetaRenglon();
            String prodId = rf.getProductoId() == null ? "" : rf.getProductoId().trim();
            String libre = rf.getMedicamento() == null ? "" : rf.getMedicamento().trim();
            if (!prodId.isEmpty()) {
                Long idProd;
                try {
                    idProd = Long.parseLong(prodId);
                } catch (NumberFormatException e) {
                    throw new ReglaException("Renglón " + fila + ": el producto elegido no es válido.");
                }
                Producto p = productos.findById(idProd).filter(Producto::isActivo)
                        .orElseThrow(() -> new ReglaException("Renglón " + fila + ": el producto elegido no está activo."));
                r.setProducto(p);
                r.setMedicamento(p.getNombre());
            } else {
                if (libre.length() < 2 || libre.length() > 150) {
                    throw new ReglaException("Renglón " + fila + ": elige un medicamento del inventario o escribe su nombre (2 a 150 caracteres).");
                }
                r.setMedicamento(libre);
            }
            r.setDosis(campo(rf.getDosis(), "Renglón " + fila + ": captura la dosis", 100));
            r.setFrecuencia(campo(rf.getFrecuencia(), "Renglón " + fila + ": captura la frecuencia", 100));
            r.setDuracion(campo(rf.getDuracion(), "Renglón " + fila + ": captura la duración", 100));
            String ind = rf.getIndicaciones() == null ? "" : rf.getIndicaciones().trim();
            if (ind.length() > 500) throw new ReglaException("Renglón " + fila + ": las indicaciones admiten hasta 500 caracteres.");
            r.setIndicaciones(ind.isEmpty() ? null : ind);
            renglones.add(r);
        }
        if (renglones.isEmpty()) {
            throw new ReglaException("Agrega al menos un medicamento en la receta.");
        }

        Receta receta = new Receta();
        receta.setConsulta(c);
        receta.setVeterinarioNombre(vet.getNombre() + " " + vet.getApellidos());
        receta.setCedulaProfesional(vet.getCedulaProfesional());
        receta.setCreadoPor(vet);
        receta.setCreadoEn(LocalDateTime.now());
        for (RecetaRenglon r : renglones) {
            r.setReceta(receta);
            receta.getRenglones().add(r);
        }
        return recetas.save(receta);
    }

    @Transactional(readOnly = true)
    public byte[] generarPdf(Long recetaId) {
        Receta r = obtener(recetaId);
        Mascota m = r.getConsulta().getMascota();
        Cliente dueño = m.getCliente();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.LETTER, 42, 42, 42, 42);
        try {
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(14, 90, 82));
            Font sub = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.DARK_GRAY);
            Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
            Font gris = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(79, 97, 94));
            Font encabezadoTabla = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);

            Paragraph pTitulo = new Paragraph("Clínica Veterinaria Mascotas", titulo);
            doc.add(pTitulo);
            doc.add(new Paragraph("Receta médica veterinaria · Folio " + r.getFolio() + " · " + r.getCreadoEn().format(FECHA), gris));
            doc.add(Chunk.NEWLINE);

            PdfPTable datos = new PdfPTable(2);
            datos.setWidthPercentage(100);
            datos.setSpacingAfter(12f);
            datos.addCell(celdaSinBorde("Paciente: " + m.getNombre() + " (" + m.getCodigo() + ")", sub));
            datos.addCell(celdaSinBorde("Propietario: " + dueño.getNombreCompleto(), normal));
            datos.addCell(celdaSinBorde("Especie: " + m.getEspecie().getTexto() + (m.getRaza() != null && !m.getRaza().isBlank() ? " · " + m.getRaza() : ""), normal));
            datos.addCell(celdaSinBorde("Peso en consulta: " + r.getConsulta().getPeso().stripTrailingZeros().toPlainString() + " kg", normal));
            doc.add(datos);

            PdfPTable tabla = new PdfPTable(new float[]{2.5f, 1.4f, 1.5f, 1.3f, 2.3f});
            tabla.setWidthPercentage(100);
            tabla.setSpacingAfter(20f);
            Color verde = new Color(14, 90, 82);
            for (String h : new String[]{"Medicamento", "Dosis", "Frecuencia", "Duración", "Indicaciones"}) {
                PdfPCell c = new PdfPCell(new Phrase(h, encabezadoTabla));
                c.setBackgroundColor(verde);
                c.setPadding(6f);
                tabla.addCell(c);
            }
            for (RecetaRenglon ren : r.getRenglones()) {
                tabla.addCell(celdaTabla(ren.getMedicamento(), normal));
                tabla.addCell(celdaTabla(ren.getDosis(), normal));
                tabla.addCell(celdaTabla(ren.getFrecuencia(), normal));
                tabla.addCell(celdaTabla(ren.getDuracion(), normal));
                tabla.addCell(celdaTabla(ren.getIndicaciones() == null ? "—" : ren.getIndicaciones(), normal));
            }
            doc.add(tabla);

            Paragraph firma = new Paragraph();
            firma.setSpacingBefore(24f);
            firma.add(new Phrase("Médico veterinario: " + r.getVeterinarioNombre() + "\n", sub));
            firma.add(new Phrase("Cédula profesional: " + r.getCedulaProfesional(), normal));
            doc.add(firma);
        } catch (DocumentException e) {
            throw new IllegalStateException("No se pudo generar el PDF de la receta.", e);
        } finally {
            doc.close();
        }
        return out.toByteArray();
    }

    private static PdfPCell celdaSinBorde(String texto, Font f) {
        PdfPCell c = new PdfPCell(new Phrase(texto, f));
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(3f);
        return c;
    }

    private static PdfPCell celdaTabla(String texto, Font f) {
        PdfPCell c = new PdfPCell(new Phrase(texto, f));
        c.setPadding(5f);
        c.setBorderColor(new Color(201, 216, 213));
        return c;
    }

    private static String campo(String valor, String mensaje, int max) {
        String t = valor == null ? "" : valor.trim();
        if (t.isEmpty()) throw new ReglaException(mensaje + ".");
        if (t.length() > max) throw new ReglaException(mensaje + " (máximo " + max + " caracteres).");
        return t;
    }
}
