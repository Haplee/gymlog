## GymLog 6.3.9

### Corregido

- El ✓ ahora **desmarca** una serie completada (toggle) y lo confirma con un **destello ámbar**; el aviso verde ya **no se queda pegado** en la fila.
- Las series heredadas (autogeneradas) que se desmarcan **no se guardan como propias** (se conserva su estado de fila autogenerada).
- Textos que aparecían como **clave cruda**: "Desmarcar serie", tipo de serie **"Bilbo"** y **"Iniciar <ejercicio>"**; aria-label de historial corregido en español e inglés.

### Interno

- Tests de regresión de **toggle**, **destello** y **autofilled**; paridad i18n **es/en**.

### Notas

- APK release firmado: **GymLog-v6.3.9.apk**.
- Desmarcar una serie **no la elimina del guardado** si eliges "guardar todas"; usa "solo completadas" para excluirla.
