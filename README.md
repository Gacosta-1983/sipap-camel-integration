# Integración SIPAP con Apache Camel

## Descripción del proyecto

Este proyecto implementa una simulación de integración bancaria basada en SIPAP utilizando **Java 21**, **Apache Camel 4.14.2** y **Maven**.

El objetivo es demostrar el funcionamiento de un mediador de integración capaz de recibir transferencias representadas mediante mensajes QR en formato **TLV (Tag-Length-Value)**, transformarlas a un modelo canónico, validar sus datos y direccionarlas hacia distintas entidades financieras.

Para la simulación se utilizan tres entidades:

- ITAU — código `0015`
- ATLAS — código `0007`
- FAMILIAR — código `0020`

Además, se implementan diferentes **Enterprise Integration Patterns (EIP)** mediante Apache Camel.

---

# Tecnologías utilizadas

- Java 21
- Apache Camel 4.14.2
- Apache Maven
- Jackson Databind
- SLF4J Simple
- Visual Studio Code
- Git
- GitHub

---

# Arquitectura general

El sistema utiliza Apache Camel como mediador entre los productores de mensajes y los consumidores bancarios.

```text
                     ┌──────────────────────┐
                     │      PRODUCTOR       │
                     │       QR / TLV       │
                     └──────────┬───────────┘
                                │
                                ▼
                         direct:sipap-in
                                │
                  ┌─────────────┴─────────────┐
                  │                           │
                  │ Wire Tap                  │
                  ▼                           ▼
             AUDITORÍA                MESSAGE TRANSLATOR
          direct:auditoria               TLV → Modelo
                                           Canónico
                                              │
                                              ▼
                                          VALIDATOR
                                              │
                              ┌───────────────┴──────────────┐
                              │                              │
                            Válida                        Inválida
                              │                              │
                              ▼                              ▼
                     CONTENT-BASED ROUTER             direct:rechazadas
                       /       |       \
                      /        |        \
                     ▼         ▼         ▼
                   ITAU      ATLAS    FAMILIAR
                     │         │         │
                     ▼         ▼         ▼
                PROCESADA  PROCESADA  PROCESADA


Error técnico de parsing
          │
          ▼
  DEAD LETTER CHANNEL
          │
          ▼
  direct:dead-letter
          │
          ▼
      RECHAZADA
```

---

# Formato QR TLV

Los mensajes de transferencia se representan mediante una cadena TLV.

TLV significa:

- **Tag:** identifica el campo.
- **Length:** indica la longitud del valor.
- **Value:** contiene el valor correspondiente.

Ejemplo:

```text
00020101021232400014py.gov.bcp.sip0104001502101234567890...
```

El proyecto interpreta estos campos y los transforma a una representación interna de la transferencia.

---

# Modelo canónico

Después de interpretar el mensaje TLV, el sistema lo transforma a un objeto `Transferencia`.

Ejemplo:

```json
{
  "idTransaccion": "TX-TEST-001",
  "payloadFormatIndicator": "01",
  "pointOfInitiationMethod": "12",
  "merchantAccountInformation": {
    "globallyUniqueIdentifier": "py.gov.bcp.sip",
    "codigoEntidad": "0015",
    "numeroCuenta": "1234567890"
  },
  "merchantCategoryCode": "5731",
  "transactionCurrency": "600",
  "transactionAmount": 15000,
  "countryCode": "PY",
  "merchantName": "JUAN PEREZ",
  "merchantCity": "ASUNCION",
  "crc": "A1B2"
}
```

El modelo canónico permite que los consumidores trabajen con una estructura común sin necesidad de interpretar directamente el mensaje TLV.

---

# Patrones EIP implementados

## 1. Message Channel

Apache Camel utiliza canales `direct:` para comunicar las diferentes partes de la integración.

Ejemplos:

```text
direct:sipap-in
direct:itau
direct:atlas
direct:familiar
direct:auditoria
direct:rechazadas
direct:dead-letter
```

Esto permite desacoplar las distintas etapas del procesamiento.

---

## 2. Pipes and Filters

La transferencia atraviesa diferentes etapas de procesamiento:

```text
QR
 ↓
Parser
 ↓
Message Translator
 ↓
Validator
 ↓
Router
 ↓
Consumidor
```

Cada etapa cumple una responsabilidad específica.

---

## 3. Message Translator

El mensaje QR original se encuentra en formato TLV.

El `TransferenciaTranslator` convierte este mensaje a un objeto `Transferencia`, utilizado como modelo canónico por el resto de la aplicación.

```text
QR TLV
   ↓
TransferenciaTranslator
   ↓
Modelo Canónico
```

---

## 4. Content-Based Router

Apache Camel analiza el código de entidad contenido en el modelo canónico y decide qué consumidor debe recibir la transferencia.

```text
0015 → ITAU
0007 → ATLAS
0020 → FAMILIAR
```

El direccionamiento se realiza mediante `choice()` y `when()`.

---

## 5. Message Filter

Antes de enviar una transferencia al banco correspondiente se verifican las reglas de validación.

Los mensajes inválidos son separados del flujo normal y enviados a:

```text
direct:rechazadas
```

Entre las validaciones implementadas se encuentran:

- Entidad bancaria válida.
- Monto permitido.
- CRC esperado.
- Integridad de los datos.

---

## 6. Correlation Identifier

Cada transferencia posee un identificador único.

Ejemplo:

```text
TX-TEST-001
TX-TEST-002
TX-TEST-003
```

Este identificador se mantiene durante las diferentes etapas del flujo y permite rastrear una operación de principio a fin.

---

## 7. Wire Tap

El patrón **Wire Tap** permite enviar una copia del mensaje original a una ruta de auditoría sin interrumpir el procesamiento principal.

```text
                 ┌──→ AUDITORÍA
                 │
TRANSFERENCIA ────┤
                 │
                 └──→ PROCESAMIENTO NORMAL
```

La implementación utiliza:

```java
.wireTap("direct:auditoria")
```

La auditoría registra:

- ID de la transacción.
- QR original recibido.

---

## 8. Dead Letter Channel

Los errores técnicos producidos durante el procesamiento son enviados a una ruta especial.

```text
Error técnico
     ↓
Dead Letter Channel
     ↓
direct:dead-letter
```

Por ejemplo, si una cadena TLV indica una longitud que no coincide con los datos disponibles, el parser genera una excepción.

El Dead Letter Channel captura el error y genera una respuesta controlada:

```json
{
  "idTransaccion": "TX-TEST-005",
  "estado": "RECHAZADA",
  "mensaje": "Longitud incorrecta para el tag 63"
}
```

Esto evita que un mensaje defectuoso interrumpa el sistema completo.

---

# Consumidores

El proyecto implementa tres consumidores bancarios.

| Entidad | Código |
|---|---|
| ITAU | `0015` |
| ATLAS | `0007` |
| FAMILIAR | `0020` |

Cada consumidor recibe el **modelo canónico**, no el QR TLV original.

Cuando la operación es válida devuelve un resultado como:

```json
{
  "estado": "PROCESADA"
}
```

---

# Casos de prueba

El proyecto incluye siete escenarios automáticos.

| Caso | Escenario | Resultado esperado |
|---|---|---|
| 1 | Transferencia válida ITAU | PROCESADA |
| 2 | Transferencia válida ATLAS | PROCESADA |
| 3 | Transferencia válida FAMILIAR | PROCESADA |
| 4 | Banco desconocido | RECHAZADA |
| 5 | Longitud TLV incorrecta | DEAD LETTER / RECHAZADA |
| 6 | Monto igual a 10.000.000 | RECHAZADA |
| 7 | CRC inválido | RECHAZADA |

---

# Resultados obtenidos

## Caso 1 — ITAU

```text
TX-TEST-001
Código entidad: 0015
Monto: 15000
Resultado: PROCESADA
```

## Caso 2 — ATLAS

```text
TX-TEST-002
Código entidad: 0007
Monto: 25000
Resultado: PROCESADA
```

## Caso 3 — FAMILIAR

```text
TX-TEST-003
Código entidad: 0020
Monto: 35000
Resultado: PROCESADA
```

## Caso 4 — Banco desconocido

```text
TX-TEST-004
Código entidad: 9999
Resultado: RECHAZADA
Motivo: Banco destino desconocido: 9999
```

## Caso 5 — TLV incorrecto

```text
TX-TEST-005
Resultado: RECHAZADA
Dead Letter Channel: ACTIVADO
Motivo: Longitud incorrecta para el tag 63
```

## Caso 6 — Monto máximo

```text
TX-TEST-006
Monto: 10000000
Resultado: RECHAZADA
Motivo: El monto supera o iguala el máximo permitido
```

## Caso 7 — CRC inválido

```text
TX-TEST-007
CRC: XXXX
Resultado: RECHAZADA
Motivo: Checksum inválido. Se esperaba A1B2
```

---

# Compilación

Desde la carpeta raíz del proyecto ejecutar:

```bash
mvn clean compile
```

Una compilación correcta debe finalizar con:

```text
BUILD SUCCESS
```

---

# Ejecución

La clase principal del proyecto es:

```text
py.edu.sipap.Main
```

Al iniciar correctamente Apache Camel se muestran las rutas disponibles y los siete escenarios se ejecutan automáticamente.

La aplicación permanece activa durante aproximadamente 17 segundos para permitir la ejecución de todos los casos.

---

# Estructura del proyecto

```text
sipap-camel-integration/
│
├── evidencias/
│
├── src/
│   └── main/
│       └── java/
│           └── py/
│               └── edu/
│                   └── sipap/
│                       ├── generator/
│                       │   └── QrGenerator.java
│                       ├── model/
│                       │   ├── MerchantAccountInformation.java
│                       │   ├── ResultadoTransferencia.java
│                       │   └── Transferencia.java
│                       ├── parser/
│                       │   └── TlvParser.java
│                       ├── translator/
│                       │   └── TransferenciaTranslator.java
│                       ├── validator/
│                       │   └── TransferenciaValidator.java
│                       └── Main.java
│
├── pom.xml
├── .gitignore
└── README.md
```

---

# Flujo de una transferencia

Una transferencia válida sigue aproximadamente el siguiente recorrido:

```text
1. Productor genera QR
           ↓
2. direct:sipap-in
           ↓
3. Wire Tap → Auditoría
           ↓
4. Parser TLV
           ↓
5. Message Translator
           ↓
6. Modelo Canónico
           ↓
7. Validator
           ↓
8. Content-Based Router
           ↓
9. ITAU / ATLAS / FAMILIAR
           ↓
10. Resultado PROCESADA
```

En caso de una regla de negocio inválida:

```text
Validator
    ↓
direct:rechazadas
    ↓
RECHAZADA
```

En caso de un error técnico:

```text
Parser / Translator
       ↓
Dead Letter Channel
       ↓
direct:dead-letter
       ↓
RECHAZADA
```

---

# Evidencias de ejecución

Las siguientes evidencias documentan la implementación y ejecución del proyecto.

## Evidencia 01 — Estructura del proyecto

Permite observar la organización del código fuente y los paquetes utilizados.

![Estructura del proyecto](evidencias/01_estructura_proyecto.png.png)

---

## Evidencia 02 — Compilación Maven

Compilación correcta del proyecto utilizando Java 21 y Maven.

![Maven Build Success](evidencias/02_maven_build_success.png)

---

## Evidencia 03 — Inicio de rutas Apache Camel

Demuestra el inicio del contexto de Apache Camel y las rutas implementadas.

![Inicio Apache Camel](evidencias/03_inicio_rutas_apache_camel.png)

---

## Evidencia 04 — Transferencia ITAU

Procesamiento exitoso de la transferencia `TX-TEST-001` correspondiente a ITAU.

![Transferencia ITAU](evidencias/04_itau_transferencia_procesada.png)

---

## Evidencia 05 — Transferencia ATLAS

Procesamiento exitoso de `TX-TEST-002` correspondiente a ATLAS.

![Transferencia ATLAS](evidencias/05_atlas_transferencia_procesada.png)

---

## Evidencia 06 — Transferencia FAMILIAR

Procesamiento exitoso de `TX-TEST-003` correspondiente a FAMILIAR.

![Transferencia FAMILIAR](evidencias/06_familiar_transferencia_procesada.png)

---

## Evidencia 07 — Banco desconocido

Validación de una transferencia dirigida al código de entidad `9999`.

El sistema rechaza correctamente la operación.

![Banco desconocido](evidencias/07_banco_desconocido_rechazado.png)

---

## Evidencia 08 — TLV inválido

Prueba de manejo de un mensaje TLV con longitud incorrecta.

El error es controlado mediante el **Dead Letter Channel**.

![TLV inválido](evidencias/08_tlv_invalido_rechazado.png)

---

## Evidencia 09 — Validación de monto máximo

Transferencia con monto igual a `10.000.000`.

La operación es rechazada de acuerdo con la regla implementada.

![Monto máximo](evidencias/09_monto_maximo_rechazado.png)

---

## Evidencia 10 — CRC inválido

Prueba realizada utilizando el CRC `XXXX`.

El sistema detecta que el checksum no coincide con el valor esperado.

![CRC inválido](evidencias/10_crc_invalido_rechazado.png)

---

## Evidencia 11 — Wire Tap de auditoría

Demuestra el funcionamiento del patrón **Wire Tap**, mediante el cual se registra una copia de la transferencia para auditoría sin interrumpir el flujo principal.

![Wire Tap](evidencias/11_wire_tap_auditoria.png)

---

## Evidencia 12 — Dead Letter Channel

Demuestra el tratamiento controlado de errores técnicos mediante el patrón **Dead Letter Channel**.

![Dead Letter Channel](evidencias/12_dead_letter_channel.png.png)

---

## Evidencia 13 — Arquitectura SIPAP con Apache Camel

Representación visual de la arquitectura implementada y del flujo entre productor, mediador, modelo canónico, validación, enrutamiento y consumidores.

![Arquitectura SIPAP Apache Camel](evidencias/13_arquitectura_sipap_apache_camel.png.png)

---

# Conclusión

El proyecto demuestra cómo **Apache Camel** puede utilizarse como mediador de integración para desacoplar productores y consumidores dentro de un escenario de transferencias bancarias.

El uso de un **modelo canónico** evita que cada entidad financiera tenga que interpretar directamente el formato TLV. Además, los patrones EIP permiten organizar responsabilidades como transformación, validación, enrutamiento, auditoría, correlación y tratamiento de errores.

Los siete escenarios implementados permiten verificar tanto operaciones exitosas como situaciones de rechazo, demostrando el funcionamiento integral del flujo de integración.

La implementación permite aplicar de manera práctica conceptos de integración de sistemas utilizando Java, Apache Camel y patrones Enterprise Integration Patterns.