package py.edu.sipap.parser;

import java.util.LinkedHashMap;
import java.util.Map;

public class TlvParser {

    /**
     * Parsea una cadena TLV.
     * Formato:
     * TAG (2 caracteres) + LONGITUD (2 caracteres) + VALOR
     */
    public static Map<String, String> parse(String tlv) {

        Map<String, String> campos = new LinkedHashMap<>();

        if (tlv == null || tlv.isBlank()) {
            throw new IllegalArgumentException("La cadena TLV está vacía");
        }

        int posicion = 0;

        while (posicion < tlv.length()) {

            // Deben existir al menos 4 caracteres:
            // 2 para TAG + 2 para LONGITUD
            if (posicion + 4 > tlv.length()) {
                throw new IllegalArgumentException(
                    "Estructura TLV incompleta en posición " + posicion
                );
            }

            String tag = tlv.substring(posicion, posicion + 2);
            posicion += 2;

            String longitudTexto = tlv.substring(posicion, posicion + 2);
            posicion += 2;

            int longitud;

            try {
                longitud = Integer.parseInt(longitudTexto);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                    "Longitud inválida para el tag " + tag
                );
            }

            if (posicion + longitud > tlv.length()) {
                throw new IllegalArgumentException(
                    "Longitud incorrecta para el tag " + tag
                );
            }

            String valor = tlv.substring(
                posicion,
                posicion + longitud
            );

            posicion += longitud;

            campos.put(tag, valor);
        }

        return campos;
    }


    /**
     * Parsea específicamente el contenido del
     * Merchant Account Information (Tag 32).
     */
    public static Map<String, String> parseMerchantAccount(
            String merchantAccount) {

        if (merchantAccount == null || merchantAccount.isBlank()) {
            throw new IllegalArgumentException(
                "Merchant Account Information está vacío"
            );
        }

        return parse(merchantAccount);
    }
}