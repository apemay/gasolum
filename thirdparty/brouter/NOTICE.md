# BRouter (código de terceros)

- **Proyecto original:** https://github.com/abrensch/brouter
- **Versión incorporada:** `v1.7.10` (etiqueta del repositorio original).
- **Licencia:** MIT (ver `LICENSE` en esta carpeta). Compatible con GPLv3.
- **Qué se copia:** los módulos `brouter-util`, `brouter-codec`,
  `brouter-expressions`, `brouter-mapaccess` y `brouter-core`, en
  `src/{util,codec,expressions,mapaccess,core}/java`, sin modificaciones de
  código.
- **Recursos añadidos:** `src/main/resources/profiles2/car-fast.brf`,
  `car-eco.brf` y `lookups.dat`, descargados de
  `https://brouter.de/brouter/profiles2/` el 2026-12-12. Son perfiles del
  proyecto BRouter bajo la misma licencia.
- **Datos de mapas:** los segmentos `.rd5` los descarga el usuario desde
  `https://brouter.de/brouter/segments4/`. Los datos subyacentes son de
  OpenStreetMap (ODbL) y requieren atribución.

Cualquier actualización debe repetir el mismo procedimiento y anotarse aquí con
la nueva etiqueta y fecha.
