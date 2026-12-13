# Matriz de permisos

TEC = Técnico de Mantenimiento · ESP = Especialista Técnico · SUP = Supervisor de Planta ·
DOC = Administrador Documental · PLA = Administrador de Plataforma · AUD = Auditor de Seguridad

La autorización se verifica siempre en el servidor. Además del rol, se aplica el **alcance**: plantas (y activos,
si hay restricción) asignados al usuario. El Administrador de Plataforma ve toda la estructura industrial.

| Operación | TEC | ESP | SUP | DOC | PLA | AUD |
|---|:-:|:-:|:-:|:-:|:-:|:-:|
| Iniciar sesión, ver su perfil, cerrar sesión | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| Ver plantas, líneas y activos | su alcance | su alcance | su alcance | su alcance | todo | su alcance |
| Crear, editar y desactivar plantas, líneas y activos | | | | | ✔ | |
| Gestionar usuarios, roles, plantas y activos asignados | | | | | ✔ | |
| Crear incidencia | ✔ | | | | | |
| Consultar incidencias y adjuntos | las propias | las escaladas | las de su planta | | | |
| Escalar incidencia | su autor | | | | | |
| Registrar feedback | ✔ | | | | | |
| Iniciar revisión, registrar dictamen, resolver, cerrar | | ✔ | | | | |
| Solicitar reapertura | | ✔ | | | | |
| Aprobar o rechazar reapertura | | | ✔ | | | |
| Reasignar responsable | | | ✔ | | | |
| Ver tablero de métricas | ✔ | ✔ | ✔ | | | |
| Registrar, editar, revisar, aprobar y versionar documentos | | | | ✔ | | |
| Consultar documentos | VIGENTES de su planta | VIGENTES de su planta | VIGENTES de su planta | todos | sin acceso | todos (solo lectura) |
| Consultar auditoría y trazabilidad | | | | | | ✔ |

Reglas adicionales:

- El Administrador de Plataforma no puede aprobar documentos ni dictámenes técnicos.
- El Auditor no puede modificar ni borrar nada: no existen operaciones de escritura para él, y la base de datos
  rechaza `UPDATE` y `DELETE` sobre `audit_events`.
- Nadie decide su propia solicitud de reapertura.
- Un administrador no puede deshabilitarse ni quitarse el rol de administrador a sí mismo.
- Toda denegación (403) queda registrada como `ACCESS_DENIED`.
