# Integración SIPAP con Apache Camel – Tarea 2

## Integrantes

- Gustavo Acosta
- Saulo Cáceres

---

## Descripción del proyecto

Este proyecto implementa una simulación de integración bancaria basada en SIPAP utilizando Java 21, Apache Camel 4.14.2, Apache ActiveMQ Artemis, JMS, WireMock, Docker y Maven.

La solución recibe transferencias mediante una API REST, conserva los metadatos de la operación, interpreta el QR en formato TLV (Tag-Length-Value), transforma la información a un modelo canónico, aplica reglas de negocio, publica las transferencias aceptadas en colas de Apache ActiveMQ Artemis y finalmente simula la integración REST con los bancos destinatarios mediante WireMock.

### Entidades simuladas

- ITAU — código `0015`
- ATLAS — código `0007`
- FAMILIAR — código `0020`

La implementación extiende la funcionalidad desarrollada en la Tarea 1 y mantiene el parser TLV, el modelo canónico, las validaciones del QR y el enrutamiento por entidad financiera.

---

# Tecnologías utilizadas

- Java 21
- Apache Camel 4.14.2
- Apache ActiveMQ Artemis
- JMS
- WireMock 3.13.2
- Docker
- Docker Compose
- Maven
- Jackson Databind
- SLF4J Simple
- Visual Studio Code

---

# Arquitectura general

El flujo principal implementado es:

```text
Cliente REST
     |
     | POST /api/transferencias
     v
Apache Camel REST API
     |
     | contrato JSON + idempotencia
     v
Mediador SIPAP
     |
     | QR TLV
     v
Message Translator
     |
     v
Modelo canónico Transferencia
     |
     | validación de reglas de negocio
     | monto <= 10.000.000
     v
Apache ActiveMQ Artemis
     |
     v
sipap.entrada
     |
     | consumo + validación de fecha
     v
Content Based Router
     |
     +----------------+----------------+----------------+
     |                |                |
     v                v                v
 sipap.itau       sipap.atlas     sipap.familiar
     |                |                |
     v                v                v
 Consumidor       Consumidor       Consumidor
     |                |                |
     +---------- REST Request-Reply ---+
                      |
                      v
                   WireMock
                      |
                      v
                Resultado final
```

El diagrama completo de la arquitectura se encuentra en:

```text
evidencias/34_Arquitectura_SIPAP_con_Apache_Camel.png
```

---

# API REST de entrada

## Endpoint

```text
POST http://localhost:8081/api/transferencias
```

## Content-Type

```text
application/json
```

## Ejemplo de petición

```json
{
  "id_transaccion": "TX000001",
  "fecha_transaccion": "2026-08-24",
  "qr": "00020101021232400014py.gov.bcp.sip01040015021012345678905204573153036005405150005802PY5910JUAN PEREZ6008ASUNCION6304A1B2",
  "monto": "15000"
}
```

> IMPORTANTE: `fecha_transaccion` debe corresponder a la fecha actual de ejecución de la prueba, debido a que el consumidor valida la fecha utilizando la zona horaria `America/Asuncion`.

La cadena `qr` se recibe sin modificar y posteriormente se entrega al parser/translator de la solución.

---

# Respuesta aceptada

Cuando la solicitud supera las validaciones iniciales y es publicada correctamente en Artemis:

```json
{
  "id_transaccion": "TX000001",
  "estado": "ACEPTADA_PARA_PROCESAMIENTO",
  "mensaje": "Transferencia enviada a la cola"
}
```

---

# Respuesta rechazada por regla de monto

```json
{
  "id_transaccion": "TX000001",
  "estado": "RECHAZADA",
  "mensaje": "El monto supera máximo permitido"
}
```

---

# Respuesta por transacción duplicada

```json
{
  "id_transaccion": "TX000001",
  "estado": "RECHAZADA",
  "mensaje": "Transaccion duplicada: id_transaccion ya procesado"
}
```

---

# Modelo canónico

El QR recibido se interpreta mediante el parser TLV y se transforma a un objeto `Transferencia`.

Entre los datos utilizados se encuentran:

- `idTransaccion`
- identificador de formato del payload
- método de iniciación
- información de la cuenta del comercio
- código de entidad financiera
- `transactionAmount`
- moneda
- país
- nombre del comercio
- ciudad
- CRC

La lógica de integración trabaja con el modelo canónico y evita acoplar directamente el parser y las clases de dominio a JMS o Apache ActiveMQ Artemis.

---

# Validación del monto

La regla de monto se aplica después de transformar el QR al modelo canónico y antes de publicar la transferencia en Artemis.

## Regla implementada

```text
monto <= 10.000.000  -> puede publicarse
monto >  10.000.000  -> RECHAZADA
```

Mensaje exacto de rechazo:

```text
El monto supera máximo permitido
```

## Casos comprobados

```text
10.000.000 -> ACEPTADA_PARA_PROCESAMIENTO
10.000.001 -> RECHAZADA
```

Una transferencia rechazada por esta regla no debe continuar hacia el broker.

---

# Apache ActiveMQ Artemis

El broker se ejecuta mediante Docker y Apache Camel se conecta utilizando JMS.

## Colas utilizadas

| Cola | Responsabilidad |
|---|---|
| `sipap.entrada` | Cola de entrada para transferencias aceptadas |
| `sipap.itau` | Transferencias destinadas a ITAU |
| `sipap.atlas` | Transferencias destinadas a ATLAS |
| `sipap.familiar` | Transferencias destinadas a FAMILIAR |

Las colas utilizadas son punto a punto (`ANYCAST`).

La consola administrativa de Artemis se encuentra en:

```text
http://localhost:8161/console/artemis
```

En la consola se pueden comprobar las colas, conexiones, consumidores y mensajes administrados por el broker.

---

# Validación de fecha en consumidor

La validación de `fecha_transaccion` se realiza después de consumir la transferencia desde `sipap.entrada`.

## Zona horaria utilizada

```text
America/Asuncion
```

## Regla

```text
fecha_transaccion == fecha actual -> continúa el procesamiento

fecha_transaccion != fecha actual -> RECHAZADA
```

Ejemplo de rechazo:

```json
{
  "idTransaccion": "TX-FINAL-FECHA-INVALIDA-002",
  "estado": "RECHAZADA",
  "mensaje": "La fecha de transaccion no coincide con la fecha actual"
}
```

El banco mock solamente es invocado cuando la validación de fecha resulta exitosa.

---

# Enrutamiento por banco

Después de consumir la transferencia desde `sipap.entrada`, Apache Camel utiliza el código de entidad del modelo canónico para determinar el banco destinatario.

```text
0015 -> sipap.itau
0007 -> sipap.atlas
0020 -> sipap.familiar
```

Una entidad bancaria no reconocida produce una transferencia rechazada con el motivo correspondiente.

Este comportamiento representa la aplicación del patrón **Content Based Router**.

---

# WireMock – Bancos simulados

WireMock se ejecuta mediante Docker en:

```text
http://localhost:8080
```

## Mappings configurados

```text
wiremock/mappings/banco-itau.json
wiremock/mappings/banco-atlas.json
wiremock/mappings/banco-familiar.json
wiremock/mappings/banco-atlas-rechazo.json
```

## Endpoints

```text
POST /api/transferencias/itau
POST /api/transferencias/atlas
POST /api/transferencias/familiar
```

---

# Ejemplo de respuesta exitosa

```json
{
  "banco": "ITAU",
  "estado": "PROCESADA",
  "codigo": "00",
  "mensaje": "Transferencia procesada correctamente"
}
```

---

# Ejemplo de respuesta rechazada

Para el caso de prueba:

```text
TX-MOCK-RECHAZO-001
```

ATLAS devuelve:

```json
{
  "banco": "ATLAS",
  "estado": "RECHAZADA",
  "codigo": "51",
  "mensaje": "Transferencia rechazada por el banco"
}
```

Camel interpreta la respuesta recibida y genera un resultado final asociado con el mismo identificador de transacción.

---

# Patrones Enterprise Integration Patterns aplicados

La solución utiliza distintos patrones de integración para organizar el flujo de mensajes y desacoplar sus componentes.

## 1. Message Channel

Se utilizan canales internos de Apache Camel y canales externos JMS.

### Canales internos

```text
direct:sipap-in
direct:auditoria
direct:rechazadas
direct:dead-letter
```

### Canales externos

```text
jms:queue:sipap.entrada
jms:queue:sipap.itau
jms:queue:sipap.atlas
jms:queue:sipap.familiar
```

Los canales internos coordinan el procesamiento dentro de Camel, mientras que Artemis permite desacoplar productores y consumidores mediante colas JMS.

---

## 2. Idempotent Receiver

La API evita que un mismo `id_transaccion` sea aceptado más de una vez durante la ejecución de la aplicación.

Ejemplo:

```text
TX-IDEMP-001 - primera solicitud
-> ACEPTADA_PARA_PROCESAMIENTO

TX-IDEMP-001 - segunda solicitud
-> RECHAZADA
-> Transaccion duplicada: id_transaccion ya procesado
```

Para esta práctica, el repositorio de idempotencia es simple y se mantiene localmente en memoria.

### Limitación

Al reiniciar la aplicación, el registro de identificadores procesados se reinicia y no se comparte entre múltiples instancias.

---

## 3. Correlation Identifier

El campo `id_transaccion` se conserva durante todo el flujo de integración.

Ejemplo:

```text
API REST
TX-FINAL-FECHA-VALIDA-004
        |
        v
sipap.entrada
TX-FINAL-FECHA-VALIDA-004
        |
        v
sipap.itau
TX-FINAL-FECHA-VALIDA-004
        |
        v
WireMock ITAU
TX-FINAL-FECHA-VALIDA-004
        |
        v
Resultado final
TX-FINAL-FECHA-VALIDA-004
```

También se utiliza como `JMSCorrelationID` durante la publicación JMS.

De esta forma es posible relacionar la solicitud inicial con los mensajes publicados, el procesamiento del consumidor y el resultado final.

---

## 4. Request-Reply

Los consumidores invocan el endpoint REST correspondiente al banco mock y esperan su respuesta.

Ejemplo:

```text
Consumidor ITAU
      |
      | POST
      v
WireMock ITAU
      |
      | JSON respuesta
      v
Consumidor ITAU
      |
      v
ResultadoTransferencia
```

La respuesta del banco se procesa y se asocia con la transferencia original mediante `id_transaccion`.

---

# Patrones adicionales

Además de los patrones principales, la solución utiliza:

- **Message Translator:** transforma el QR TLV al modelo canónico.
- **Content Based Router:** selecciona el banco según `codigoEntidad`.
- **Message Filter:** evita continuar el procesamiento de transferencias inválidas.
- **Wire Tap:** permite realizar auditoría sin modificar el flujo principal.
- **Dead Letter Channel:** maneja excepciones técnicas y genera un resultado rechazado.

El resumen gráfico de los patrones se encuentra en:

```text
evidencias/33_Patrones_EIP_Apache_Camel.png
```

---

# Auditoría mediante Wire Tap

Se utiliza:

```java
wireTap("direct:auditoria")
```

para enviar una copia del intercambio hacia una ruta de auditoría.

Esto permite registrar información relacionada con el procesamiento sin modificar ni bloquear el flujo principal de la transferencia.

---

# Dead Letter Channel

Las excepciones técnicas son redirigidas a:

```text
direct:dead-letter
```

La ruta registra:

- `id_transaccion`
- causa técnica
- estado final `RECHAZADA`

Ejemplo:

```json
{
  "idTransaccion": "TX-TEST-007",
  "estado": "RECHAZADA",
  "mensaje": "Checksum inválido. Se esperaba A1B2"
}
```

---

# Ejecución con Docker

Desde la raíz del proyecto ejecutar:

```powershell
docker compose up -d
```

Luego verificar:

```powershell
docker compose ps
```

Deben encontrarse activos:

```text
sipap-artemis
sipap-wiremock
```

Para reiniciar WireMock después de agregar o modificar mappings:

```powershell
docker compose restart wiremock
```

---

# Compilación

Ejecutar:

```powershell
mvn clean compile
```

Resultado esperado:

```text
BUILD SUCCESS
```

---

# Ejecución de Apache Camel

Ejecutar:

```powershell
mvn exec:java "-Dexec.mainClass=py.edu.sipap.Main"
```

Al iniciar correctamente, la aplicación muestra información similar a:

```text
SIPAP - TAREA 2
APACHE CAMEL + ARTEMIS JMS + REST MOCK
ITAU / ATLAS / FAMILIAR
JMS ARTEMIS + REQUEST-REPLY ACTIVADOS
COLA ENTRADA ARTEMIS: sipap.entrada
WIRE TAP DE AUDITORIA ACTIVADO
DEAD LETTER CHANNEL ACTIVADO
API REST ACTIVA: POST http://localhost:8081/api/transferencias
```

Para detener la aplicación:

```text
Ctrl + C
```

---

# Pruebas manuales reproducibles

## 1. Transferencia válida

> Antes de ejecutar esta prueba, reemplazar `fecha_transaccion` por la fecha actual en Paraguay.

```powershell
Invoke-RestMethod `
  -Uri "http://localhost:8081/api/transferencias" `
  -Method POST `
  -ContentType "application/json" `
  -Body '{
    "id_transaccion":"TX-PRUEBA-001",
    "fecha_transaccion":"2026-08-24",
    "qr":"00020101021232400014py.gov.bcp.sip01040015021012345678905204573153036005405150005802PY5910JUAN PEREZ6008ASUNCION6304A1B2",
    "monto":"15000"
  }'
```

Resultado inicial esperado:

```text
ACEPTADA_PARA_PROCESAMIENTO
```

Posteriormente, el consumidor procesa la transferencia mediante ITAU y WireMock devuelve:

```text
PROCESADA
```

---

## 2. Monto exactamente igual al máximo

```text
monto = 10000000
```

Resultado:

```text
ACEPTADA_PARA_PROCESAMIENTO
```

---

## 3. Monto superior al máximo

```text
monto = 10000001
```

Resultado:

```text
RECHAZADA
El monto supera máximo permitido
```

---

## 4. Fecha incorrecta

Utilizar una fecha diferente a la fecha actual.

Resultado en consumidor:

```text
RECHAZADA
La fecha de transaccion no coincide con la fecha actual
```

---

## 5. Idempotencia

Enviar dos veces exactamente el mismo:

```text
id_transaccion = TX-IDEMP-001
```

Primera solicitud:

```text
ACEPTADA_PARA_PROCESAMIENTO
```

Segunda solicitud:

```text
RECHAZADA
Transaccion duplicada: id_transaccion ya procesado
```

---

## 6. Banco mock exitoso

ITAU devuelve:

```text
PROCESADA
codigo 00
Transferencia procesada correctamente
```

---

## 7. Banco mock rechazado

Caso:

```text
TX-MOCK-RECHAZO-001
```

ATLAS devuelve:

```text
RECHAZADA
codigo 51
Transferencia rechazada por el banco
```

---

## 8. QR/CRC inválido

Resultado:

```text
RECHAZADA
Checksum inválido
```

---

## 9. Banco desconocido

Resultado:

```text
RECHAZADA
Banco destino no reconocido
```

---

# Evidencias

La carpeta:

```text
evidencias/
```

contiene las capturas que demuestran el funcionamiento de la solución.

Entre las pruebas documentadas se encuentran:

- estructura del proyecto;
- compilación Maven exitosa;
- inicio de rutas Apache Camel;
- procesamiento de transferencias por ITAU;
- procesamiento por ATLAS;
- procesamiento por FAMILIAR;
- rechazo de banco desconocido;
- validación TLV;
- validación de monto;
- validación CRC;
- Wire Tap;
- Dead Letter Channel;
- arquitectura;
- mappings de WireMock;
- colas de Artemis;
- conexiones de Artemis;
- consumidores de Artemis;
- Docker Desktop;
- Docker Compose;
- API REST;
- validación de fecha;
- idempotencia;
- publicación y consumo JMS;
- Correlation Identifier;
- Request-Reply;
- patrones EIP;
- arquitectura final.

---

# Evidencias finales

Las evidencias finales se encuentran numeradas dentro de la carpeta `evidencias/`.

```text
14_wiremock_3_mappings.png
15_artemis_queues.png
16_artemis_connections.png
17_artemis_consumers.png
18_docker_desktop_contenedores.png
19_docker_compose_ps.png
20_compilacion_final_build_success.png
21_ejecucion_validaciones_finales.png
22_api_rest_solicitud_aceptada.png
23_monto_supera_maximo_rechazado.png
24_prueba_fecha_transaccion.png
25_fecha_invalida_rechazada_consumidor.png
26_fecha_invalida_api_rest.png
27_idempotencia_transaccion_duplicada.png
28_fecha_valida_aceptada_procesamiento.png
29_resultado_final_itau_procesada.png
30_artemis_colas_jms_finales.png
31_publicacion_consumo_artemis.png
32_flujo_final_rest_jms_itau.png
33_Patrones_EIP_Apache_Camel.png
34_Arquitectura_SIPAP_con_Apache_Camel.png
```

Las evidencias `01` a `13` corresponden a las pruebas funcionales iniciales del proyecto, incluyendo estructura, compilación, inicio de Apache Camel, procesamiento por las entidades bancarias, validaciones, Wire Tap, Dead Letter Channel y arquitectura inicial.

Las evidencias `14` a `34` documentan la implementación final de la Tarea 2, incluyendo WireMock, Apache ActiveMQ Artemis, JMS, API REST, validaciones de monto y fecha, idempotencia, publicación y consumo de mensajes, procesamiento Request-Reply, patrones Enterprise Integration Patterns y la arquitectura final de la solución.

---

# Estructura principal

```text
sipap-camel-integration/
|
|-- src/main/java/py/edu/sipap/
|   |
|   |-- config/
|   |-- generator/
|   |-- model/
|   |-- parser/
|   |
|   |-- routes/
|   |   |-- BancoMockRoute.java
|   |   `-- RestApiRoute.java
|   |
|   |-- translator/
|   |-- validator/
|   `-- Main.java
|
|-- wiremock/
|   `-- mappings/
|       |-- banco-itau.json
|       |-- banco-atlas.json
|       |-- banco-familiar.json
|       `-- banco-atlas-rechazo.json
|
|-- evidencias/
|
|-- docker-compose.yml
|-- pom.xml
`-- README.md
```

---

# Consideraciones de diseño

El parser y el modelo canónico no conocen directamente Apache ActiveMQ Artemis ni JMS.

Apache Camel actúa como mediador entre:

- API REST;
- transformación del QR;
- validaciones;
- colas JMS;
- consumidores;
- servicios REST simulados.

Esta separación permite reemplazar en el futuro Artemis o WireMock por otros adaptadores sin necesidad de reescribir la lógica principal del dominio.

El uso de un modelo canónico también permite separar la representación externa del QR de la estructura utilizada internamente durante el procesamiento.

---

# Conclusión

La solución implementada evoluciona la integración SIPAP desarrollada en la Tarea 1 hacia una arquitectura de mensajería distribuida.

Apache ActiveMQ Artemis permite desacoplar productores y consumidores mediante JMS, mientras que Apache Camel centraliza la transformación, validación, enrutamiento y aplicación de patrones Enterprise Integration Patterns.

WireMock permite simular de manera reproducible las respuestas exitosas y rechazadas de las entidades bancarias ITAU, ATLAS y FAMILIAR.

Las pruebas realizadas demuestran el control del monto máximo permitido, la validación de fecha en el consumidor, la idempotencia de las solicitudes, la conservación del identificador de correlación, la publicación y consumo mediante JMS y el procesamiento Request-Reply con los servicios bancarios simulados.

Además, la implementación de patrones como Message Channel, Message Translator, Content Based Router, Message Filter, Idempotent Receiver, Correlation Identifier, Request-Reply, Wire Tap y Dead Letter Channel permite representar de manera práctica una arquitectura de integración empresarial basada en Apache Camel.

Con esta implementación se obtiene una solución desacoplada, organizada y reproducible que permite demostrar el flujo completo de una transferencia desde su recepción mediante REST hasta su procesamiento final por la entidad bancaria simulada.