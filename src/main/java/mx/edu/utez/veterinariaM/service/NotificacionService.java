package mx.edu.utez.veterinariaM.service;

import lombok.extern.slf4j.Slf4j;
import mx.edu.utez.veterinariaM.model.Cliente;
import org.springframework.stereotype.Service;

/**
 * Por ahora solo escribe en consola. Aquí se conectan después:
 * - SMTP (spring-boot-starter-mail + JavaMailSender)
 * - API de WhatsApp Business (RestClient, ya incluido en el pom)
 */
@Slf4j
@Service
public class NotificacionService {

    public void correo(String para, String asunto, String enlace) {
        log.info("[CORREO] Para: {} | {} | {}", para, asunto, enlace);
    }

    /** Solo citas: confirmar, reprogramar, cancelar y avisos de retraso. */
    public void whatsapp(Cliente cliente, String mensaje) {
        if (cliente == null || !cliente.isAceptaWhatsapp()) return;
        log.info("[WHATSAPP] {}: {}", cliente.getTelefono(), mensaje);
    }
}
