# Control de presencia

Proyecto de Ingeniería del Software II de Sofía Rivero. La aplicación permite registrar entradas y salidas, asignar horarios y consultar la asistencia por persona y periodo. También compara las horas previstas y trabajadas y detecta huecos en la cobertura de guardias.

## Requisitos

- JDK 21 y Maven. IntelliJ IDEA puede usar su Maven integrado.
- Un entorno gráfico para abrir el cliente Swing.
- Maven descarga Javalin 6.7.0 para el servidor HTTP, Gson 2.13.2 para JSON, SQLite JDBC 3.46.1.3 para persistencia y JUnit 5.11.4 para pruebas.

## Ejecución en IntelliJ IDEA

1. Abre la carpeta raíz del repositorio e importa su `pom.xml` como proyecto Maven. Selecciona **JDK 21** como SDK del proyecto.
2. En la ventana **Maven**, ejecuta **Lifecycle → verify** para compilar los módulos y ejecutar las pruebas.
3. En el módulo `backend`, abre `software.ulpgc.presence.BackendMain` y ejecuta su método `main`.
4. Con el backend arrancado, abre `software.ulpgc.presence.frontend.FrontendMain` en el módulo `frontend` y ejecuta su método `main`.

El backend escucha en `127.0.0.1:7070`. La interfaz abre una ventana con las pestañas **Fichar**, **Consultas** y **Horarios**.

También se puede compilar y ejecutar las pruebas desde la raíz con `mvn clean verify`.

### Configuración

| Variable | Proceso | Valor por defecto |
| --- | --- | --- |
| `PRESENCE_PORT` | Backend | `7070` |
| `PRESENCE_DB` | Backend | `data/presencia.db`, relativa al directorio de trabajo |
| `PRESENCE_ZONE` | Backend | `Atlantic/Canary` |
| `PRESENCE_API_URL` | Frontend | `http://127.0.0.1:7070` |

Con el arranque normal, el backend carga personas ficticias, horarios y fichajes de ejemplo si la base de datos aún está vacía de personas. Para empezar con una base nueva vacía, configura el argumento `--no-demo` en la ejecución de `BackendMain`.

### Prueba rápida con los datos de ejemplo

Arranca la aplicación con una base de datos nueva y deja que se carguen los datos de ejemplo. En **Consultas**, pon el día anterior al primer arranque en los campos **Desde** y **Hasta**.

1. Selecciona **Mario Vega** y pulsa **Consultar**. Su horario de restaurante prevé 8 h repartidas en dos tramos. La consulta muestra 7 h 48 min trabajadas y una incidencia de 12 min de retraso en el primer tramo.
2. Selecciona **Todas** y pulsa **Ver gráfica** para comparar las horas de cada persona en esa fecha.
3. Pulsa **Ver huecos de guardia**. El puesto de Urgencias presenta un hueco de 18 min, de 06:00 a 06:18.

## Arquitectura

### Arquitectura del sistema

```mermaid
flowchart LR
    UI["Frontend Swing"] <-->|HTTP y JSON| BE["Backend Javalin"]
    UI -.-> DTO["Contrato compartido"]
    BE -.-> DTO
    BE --> DB["SQLite"]
    BE --> CORE["Dominio"]
```

| Módulo | Responsabilidad |
| --- | --- |
| `frontend` | `PunchPanel` registra fichajes, `ReportsPanel` muestra consultas y gráficas, y `SchedulesPanel` administra horarios, asignaciones y excepciones. `PresenceClient` realiza las peticiones HTTP. |
| `contract` | `Api` define las estructuras de los mensajes JSON que usan el cliente y el servidor. |
| `backend` | Ejecuta los casos de uso y conecta los adaptadores HTTP y SQLite. |
| `core` | Contiene el modelo de horarios y las reglas de asistencia y cobertura. |

### Arquitectura interna del backend

En el backend, el adaptador de entrada `PresenceHttp` recibe la petición e invoca el puerto `PresenceUseCases`. Su implementación, `PresenceService`, delega la planificación, los fichajes y las consultas en `PlanningService`, `PunchService` y `ReportingService`. Los servicios usan el puerto de salida `PresenceStore`, implementado por `SqlitePresenceStore`. Las reglas de cálculo están en `AttendanceRules` y `CoverageRules`, dentro del dominio. `BackendMain` conecta estas piezas al arrancar.

## Modelo de horarios y asistencia

Una `Person` recibe un `WorkSchedule` mediante una `Assignment` con fechas de inicio y fin. Cada horario indica los días de inicio y uno o varios `ShiftPart`. Una `CalendarException` sustituye el horario de una fecha concreta o la convierte en día libre. Cada `Punch` conserva la persona, el tipo de evento, el instante, la jornada y el origen del fichaje.

| Tipo | Ejemplo | Cómo se representa |
| --- | --- | --- |
| Corrido | Oficina de 08:00 a 16:00 | Un tramo dentro del día. |
| Partido | Restaurante de 10:00 a 14:00 y de 17:00 a 21:00 | Dos o más tramos con pausas entre ellos. |
| Turno | Turno nocturno de 22:00 a 06:00 | Un tramo que puede terminar al día siguiente. |
| Guardia | Urgencias de 22:00 a 06:00 | Un tramo asociado a un puesto que requiere cobertura. |

El cálculo compara los tramos previstos con los intervalos entre entradas y salidas. Devuelve los minutos previstos y trabajados, la diferencia y las incidencias, como retrasos, salidas anticipadas y tramos sin presencia. SQLite guarda también un historial de operaciones consultable desde **Consultas → Historial de cambios**.

## Contrato HTTP

La URL base local es `http://127.0.0.1:7070`. Las peticiones con cuerpo usan `Content-Type: application/json`. Las fechas de los filtros siguen el formato `AAAA-MM-DD` y los instantes de fichaje se devuelven en ISO 8601.

| Método y ruta | Operación |
| --- | --- |
| `GET /api/config` | Obtener la fecha y la zona horaria del servidor. |
| `GET /api/personas` y `POST /api/personas` | Listar o registrar personas. El alta recibe `name`. |
| `GET /api/personas/{id}/presencia` | Consultar el estado actual y los fichajes de la jornada. |
| `POST /api/fichajes` | Registrar una entrada o salida. |
| `GET /api/horarios` y `POST /api/horarios` | Listar o crear horarios. El alta recibe `name`, `kind`, `days` y `parts`. Las guardias también requieren `post`. |
| `GET /api/asignaciones` y `POST /api/asignaciones` | Listar o asignar un horario con `personId`, `scheduleId`, `from` y `until`. |
| `GET /api/excepciones` y `PUT /api/excepciones` | Listar o guardar excepciones con `personId`, `date`, `scheduleId` y `reason`. Un `scheduleId` nulo indica un día libre. |
| `GET /api/consultas` | Consultar asistencia con `desde`, `hasta` y, opcionalmente, `persona`. |
| `GET /api/cobertura` | Consultar huecos de guardia con `desde` y `hasta`. |
| `GET /api/auditoria` | Consultar las últimas operaciones registradas. |

Ejemplo de cuerpo para `POST /api/fichajes`. El valor `OUT` registra una salida.

```json
{"personId": 2, "type": "IN", "origin": "SWING"}
```

Ejemplo de respuesta con `201 Created`.

```json
{
  "id": 9,
  "personId": 2,
  "type": "IN",
  "at": "2026-12-08T10:00:00Z",
  "workDate": "2026-12-08",
  "origin": "SWING"
}
```

Los errores incluyen `code` y `message`. Se devuelve `400` para JSON o fechas inválidas, `404` para una persona inexistente y `409` para duplicados, salidas sin entrada o jornadas sin horario asignado.

## Aportaciones propias

- **Detección de huecos entre guardias.** Se compara la cobertura prevista de cada puesto con los intervalos de presencia registrados. Si la guardia saliente termina a las 06:00 y el relevo entra a las 06:18, aparece un hueco de 18 minutos. Si la guardia saliente permanece hasta las 06:18, el puesto sigue cubierto. Con los datos de ejemplo, se puede probar en **Consultas → Ver huecos de guardia** para el día anterior al primer arranque.
- **Gráfica de horas previstas y trabajadas.** En **Consultas → Ver gráfica**, al elegir una persona se ven los valores por día. Con **Todas**, cada fila muestra los totales de una persona para el mismo periodo. Las barras tienen la misma escala y las filas se ordenan por horas trabajadas.

## Capturas

Capturas del cliente Swing conectado al backend con datos de prueba.

### Fichar

![Entrada registrada y estado de presencia](images/Screenshot%202026-12-08%20114126.png)

### Consultas

![Tabla de fichajes, horas e incidencias](images/Screenshot%202026-12-08%20113506.png)

### Horarios

![Formulario de horarios con ejemplos de jornada corrida, partida y guardia](images/Screenshot%202026-12-08%20113624.png)

### Gráfica de horas previstas y trabajadas

![Comparación de horas por persona durante el periodo seleccionado](images/Screenshot%202026-12-08%20113452.png)

<details>
<summary>Historial de cambios, excepciones y validación de personas</summary>

#### Historial de cambios

![Operaciones registradas en el historial](images/Screenshot%202026-12-08%20113520.png)

#### Excepciones de horario

![Cambio de horario guardado para una fecha concreta](images/Screenshot%202026-12-08%20113552.png)

#### Validación del alta de personas

![Aviso al intentar guardar una persona con el nombre vacío](images/Screenshot%202026-12-08%20113610.png)

</details>

## Verificación y límites

La compilación desde una copia limpia con JDK 21 y Maven completó las **7 pruebas de integración**. Cubren la persistencia tras reiniciar, los errores de fichaje, entradas simultáneas, jornadas partidas, excepciones, relevo de guardias y cambio de hora. También se verificó la comunicación desde Swing al registrar una entrada y una salida, consultar resultados, mostrar la comparación y guardar un horario.

Las consultas y la cobertura admiten hasta 31 días. Una entrada abierta cuenta hasta la hora de consulta y se muestra como salida pendiente si la jornada ya terminó. El proyecto está pensado para ejecución local y carece de cuentas de usuario y permisos.
