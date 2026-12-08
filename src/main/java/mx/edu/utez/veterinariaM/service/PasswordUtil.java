package mx.edu.utez.veterinariaM.service;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/** Hash seguro de contraseñas (PBKDF2 con sal), sin dependencias extra. */
public final class PasswordUtil {
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtil() {
    }

    public static String hash(String clave) {
        byte[] sal = new byte[16];
        RANDOM.nextBytes(sal);
        return b64(sal) + ":" + b64(pbkdf2(clave, sal));
    }

    public static boolean coincide(String clave, String guardado) {
        if (clave == null || guardado == null || !guardado.contains(":")) return false;
        String[] partes = guardado.split(":");
        byte[] sal = Base64.getDecoder().decode(partes[0]);
        byte[] esperado = Base64.getDecoder().decode(partes[1]);
        return MessageDigest.isEqual(esperado, pbkdf2(clave, sal));
    }

    /** Mínimo 8 caracteres, 1 mayúscula y 1 número. */
    public static boolean esSegura(String clave) {
        return clave != null && clave.length() >= 8 && clave.matches(".*[A-Z].*") && clave.matches(".*\\d.*");
    }

    private static byte[] pbkdf2(String clave, byte[] sal) {
        try {
            PBEKeySpec spec = new PBEKeySpec(clave.toCharArray(), sal, 120_000, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String b64(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }
}
