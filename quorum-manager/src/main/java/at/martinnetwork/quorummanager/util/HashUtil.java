package at.martinnetwork.quorummanager.util;

import at.martinnetwork.quorummanager.exceptions.InternalServerException;
import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Component
public class HashUtil {

    public String computeSha256(@NotNull InputStream stream) {
        try {
            if (stream.markSupported())
                stream.reset();
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int read;
            while ((read = stream.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            if (stream.markSupported())
                stream.reset();

            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException | IOException e) {
            throw new InternalServerException("Hash calculation failed", e);
        }
    }
}
