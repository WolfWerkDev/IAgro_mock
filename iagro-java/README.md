# IAgro: núcleo del prototipo en Java (POO)

Transcripción a Java 21 de la lógica del prototipo web de la Actividad 4 (`index.html`). Corresponde a la entrega final de Ingeniería de Software (Corporación Universitaria Iberoamericana). No usa librerías externas: solo requiere un JDK 17 o superior.

## Compilar y ejecutar

```bash
./compilar.sh            # compila a la carpeta out/
./ejecutar.sh pruebas    # autopruebas (CA1 a CA6, R1, R3, IA-1 y CAL)
./ejecutar.sh demo       # recorre el guion de prueba del prototipo
./ejecutar.sh consola    # sesión interactiva (admin@iagro.co / admin123, agricultor@iagro.co / agro123)
```

Sin los scripts:

```bash
javac -encoding UTF-8 -d out $(find src -name '*.java')
java -Dstdout.encoding=UTF-8 -cp out co.iagro.app.Main pruebas
```

## Estructura

| Paquete | Contenido |
|---|---|
| `co.iagro.model` | Variable, Range, Level, Crop, Farm, Packet, VarReading, ReadingRecord, Calibration, EventLog |
| `co.iagro.iot` | SensorNode (nodo ESP32 simulado), Channel (canal con pérdida), Validator (R3) |
| `co.iagro.security` | Role, User, Session, AuthService (CA1) |
| `co.iagro.assistant` | ContextBuilder, AssistantContext, LocalAssistant, LlmClient, GeminiClient, AssistantService |
| `co.iagro.app` | IAgroSystem (fachada), SelfTests, TestResult, Main |
| `co.iagro.util` | Fmt |

## Alcance

Es el núcleo de dominio y servicios. No incluye interfaz gráfica (la interfaz validada sigue siendo el prototipo web), base de datos, API REST ni firmware del ESP32. La conexión con Gemini (`GeminiClient`) está implementada, pero no se probó con una clave real. En la consola se activa con `gemini <clave>`.

Los datos son simulados, las cuentas son de demostración y el token tiene estructura JWT sin firma real.
