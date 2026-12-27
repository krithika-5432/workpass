package org.drda.passport.contractor;

import java.util.Map;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Draws the QR code of a contractor's passport. The code holds only a web
 * address with a random code in it. It holds no name and no score, and the
 * website still asks for a sign-in before it shows anything.
 */
@Component
public class PassportQr {

    private final String publicUrl;

    public PassportQr(@Value("${app.public-url}") String publicUrl) {
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    public String address(Contractor contractor) {
        return publicUrl + "/p/" + contractor.getPassportCode();
    }

    /** True when the address works only on this computer, so a phone cannot open it. */
    public boolean isOnlyLocal() {
        return publicUrl.matches("https?://(localhost|127\\.0\\.0\\.1)(:\\d+)?");
    }

    public BitMatrix squares(String text) {
        try {
            // Level Q can still be read when about a quarter of the code is dirty or torn.
            return new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.Q, EncodeHintType.MARGIN, 4));
        } catch (WriterException e) {
            throw new IllegalStateException("The QR code could not be made", e);
        }
    }

    /** An SVG picture stays sharp at any size, also on paper. */
    public String svg(String text) {
        BitMatrix squares = squares(text);
        StringBuilder path = new StringBuilder();
        for (int y = 0; y < squares.getHeight(); y++) {
            for (int x = 0; x < squares.getWidth(); x++) {
                if (squares.get(x, y)) {
                    path.append('M').append(x).append(' ').append(y).append("h1v1h-1z");
                }
            }
        }
        int size = squares.getWidth();
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 " + size + " " + size
                + "\" shape-rendering=\"crispEdges\"><rect width=\"100%\" height=\"100%\" fill=\"#fff\"/><path d=\""
                + path + "\" fill=\"#000\"/></svg>";
    }
}
