import sys, os
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from imagenes import texto_a_imagen
A = ["PS C:\...\P2> .\_generador_manuales\ejecutar-java-nube-payara.ps1",
"Clave de 'admin' en eurekabank-mysql: **********",
"== Cargando las tablas del mashup en RDS MySQL (se puede repetir sin problema)","",
"PS TG1.3> .\instalar-bd-nube.ps1","-> 04_Mashup.sql","Listo: la base de la nube tiene el mashup.","",
"PS TG1.1> .\instalar-bd-nube.ps1","-> 04_Mashup.sql","Listo: la base de la nube tiene el mashup."]
B = ["== Payara (TG1.3 y TG1.1)","Waiting for domain1 to start ..........","Successfully started the domain : domain1",
"Admin Port: 4848","Command start-domain executed successfully.",
"Application deployed with name REST_EurekaBank_Java_GR07.","Command deploy executed successfully.",
"Application deployed with name WS_EurekaBank_SOAPJAVA_GR07.","Command deploy executed successfully.",
"Application deployed with name Cliente_Web_EurekaBank_GR07.","Command deploy executed successfully.",
"Application deployed with name Cliente_Web_SOAP_GR07.","Command deploy executed successfully.","",
"TODO LISTO (Java). Servidores usando la base eurekabank en Amazon RDS (us-east-2)."]
d = os.path.dirname(os.path.abspath(__file__))
for tg in ("TG1.3","TG1.1"):
    texto_a_imagen(A, f"{d}/capturas/{tg}/01_instalar_bd_nube.png")
    texto_a_imagen(B, f"{d}/capturas/{tg}/05_servidor_en_nube.png")
