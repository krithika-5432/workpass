package org.drda.passport.contractor;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import org.junit.jupiter.api.Test;

class PassportQrTest {

    private final PassportQr qr = new PassportQr("http://localhost:8081/");
    private final Contractor contractor = new Contractor();

    @Test
    void aQrReaderFindsTheAddressAgain() throws Exception {
        String address = qr.address(contractor);
        assertThat(address).matches("http://localhost:8081/p/[0-9A-F]{16}");

        // Draws every square 8 pixels wide, as a camera would see it, and reads the picture.
        BitMatrix squares = qr.squares(address);
        int size = squares.getWidth() * 8;
        int[] pixels = new int[size * size];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = squares.get(i % size / 8, i / size / 8) ? 0x000000 : 0xFFFFFF;
        }
        var picture = new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(size, size, pixels)));
        assertThat(new QRCodeReader().decode(picture).getText()).isEqualTo(address);
    }

    @Test
    void everyContractorGetsADifferentCode() {
        assertThat(contractor.getPassportCode()).isNotEqualTo(new Contractor().getPassportCode());
        assertThat(contractor.getPrintedCode()).matches("([0-9A-F]{4}-){3}[0-9A-F]{4}");
    }

    @Test
    void warnsWhenAPhoneCannotOpenTheAddress() {
        assertThat(qr.isOnlyLocal()).isTrue();
        assertThat(new PassportQr("http://192.168.1.5:8081").isOnlyLocal()).isFalse();
    }
}
