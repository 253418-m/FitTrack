# Referencias de crecimiento locales

Copiar sin modificar al directorio de este archivo antes de compilar:

- `CDCref_d.csv`, https://www.cdc.gov/growth-chart-training/media/files/CDCref_d.csv.
  SHA-256 `b174439c6c000551f086590ba5950e345eee9228486b85893eca9d47700a9b71`.
- `who_boys_official.csv`, https://ftp.cdc.gov/pub/Health_Statistics/NCHS/growthcharts/WHO-Boys-Weight-for-length-Percentiles.csv.
  SHA-256 `e040da71179fc9fe7e9c65945ded38ef3b9cd78842b291495de9cfdd7c9ae313`.
- `who_girls_official.csv`, https://ftp.cdc.gov/pub/Health_Statistics/NCHS/growthcharts/WHO-Girls-Weight-for-length-Percentiles.csv.
  SHA-256 `62bda284c392a0371234db737ddd52e32f9b76a4df7864c8b1fdbe5018f583af`.

Los archivos OMS fueron descargados el 01/12/2026 y el CDC fue proporcionado
localmente por el usuario. Se calcula LMS sin conexión. La comparación con la
rama previa produjo 432 combinaciones CDC, 1296 umbrales y diferencia máxima
4.999733960175945e-11 por redondeo de la tabla anterior. Las 131 filas OMS
por sexo tienen diferencia cero para L, M y S. No se incluyen CSV en Git.

Fuente CDC: https://www.cdc.gov/growth-chart-training/hcp/computer-programs/sas.html
Condiciones CDC: https://www.cdc.gov/other/agencymaterials.html
Datos OMS: https://www.who.int/about/policies/publishing/data-policy/terms-and-conditions

El proyecto tiene finalidad académica no comercial. La redistribución de los
archivos OMS y del APK que los contiene requiere aclaración. Ignorar los CSV
en Git no constituye autorización para distribuir el APK. La referencia CDC
requiere atribución y ausencia de respaldo implícito de CDC.
