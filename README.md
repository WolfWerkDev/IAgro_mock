# IAgro: prototipo funcional

Prototipo web de IAgro, plataforma de monitoreo y asistencia agrícola basada en IoT e inteligencia artificial. Corresponde a la Actividad 4 de Ingeniería de Software (Corporación Universitaria Iberoamericana).

Es una aplicación estática de un solo archivo (`index.html`). Los nodos Agrolink (ESP32), el canal de comunicación y el servidor están simulados en el navegador.

## Cómo probarlo

**Desde el enlace desplegado:** abrir la URL de Vercel e ingresar con una cuenta de demostración.

**De forma local:** descargar `index.html` y abrirlo con doble clic en Chrome, Edge o Firefox. No requiere instalación ni servidor.

## Cuentas de demostración

| Rol | Correo | Contraseña |
|---|---|---|
| Administrador | admin@iagro.co | admin123 |
| Agricultor | agricultor@iagro.co | agro123 |

## Qué incluye

- Inicio de sesión con roles (el agricultor no accede a Administración ni al Simulador).
- Monitoreo de humedad, temperatura, pH y salinidad por nodo, con gráficas y rango de referencia del cultivo.
- Validación de lecturas: fuera de rango, salto brusco y valor congelado.
- Calibración de sensores por dos puntos.
- Cola local y reenvío de mediciones cuando un nodo pierde la conexión.
- Asistente agronómico que solo usa lecturas vigentes y válidas.
- Simulador de fallas y autopruebas de los criterios de aceptación.

## Asistente con Gemini (opcional)

En Asistente IA, Opciones del modelo, se puede pegar una clave de la API de Gemini y activar la casilla. La clave queda solo en la memoria del navegador. Sin clave se usa un motor local de reglas.

## Despliegue en Vercel

1. Subir esta carpeta a un repositorio de GitHub.
2. En Vercel, elegir «Add New Project» e importar el repositorio.
3. Dejar Framework Preset en «Other» y no definir comando de build ni carpeta de salida.
4. Pulsar «Deploy».
