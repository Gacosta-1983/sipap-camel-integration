package py.edu.sipap.generator;

public class QrGenerator {

    // Construye TAG + LONGITUD + VALOR
    private static String tlv(String tag, String value) {
        return tag + String.format("%02d", value.length()) + value;
    }

    // Generación normal: CRC válido A1B2
    public static String generarQr(
            String banco,
            String cuenta,
            String monto,
            String nombre,
            String ciudad) {

        return generarQrConCrc(
            banco,
            cuenta,
            monto,
            nombre,
            ciudad,
            "A1B2"
        );
    }

    // Permite generar QR con CRC personalizado para pruebas
    public static String generarQrConCrc(
            String banco,
            String cuenta,
            String monto,
            String nombre,
            String ciudad,
            String crc) {

        String merchantAccount =
                tlv("00", "py.gov.bcp.sip") +
                tlv("01", banco) +
                tlv("02", cuenta);

        return tlv("00", "01") +
               tlv("01", "12") +
               tlv("32", merchantAccount) +
               tlv("52", "5731") +
               tlv("53", "600") +
               tlv("54", monto) +
               tlv("58", "PY") +
               tlv("59", nombre) +
               tlv("60", ciudad) +
               tlv("63", crc);
    }
}