# Awk Animation (Fabric 1.21.1)

Carrega em **G** dentro do jogo e a animacao do AWK corre com a tua skin do Minecraft (sem HUD).
ESC salta a animacao. A tecla pode ser mudada em Opcoes > Controlos > "Animacao do Awk".

## Como compilar
1. Instala o JDK 21.
2. Nesta pasta corre `./gradlew build` (Windows: `gradlew.bat build`).
3. O mod fica em `build/libs/fakeawk-1.0.0.jar` (NAO uses o `-sources.jar`).
4. Poe esse .jar na pasta `mods` junto com o **Fabric API** (1.21.1) e o Fabric Loader.

## Mudar a duracao
`AwkScreen.java` -> `DURATION` (segundos). As cenas estao em tempos fixos; se mudares a duracao
total, ajusta tambem os tempos dentro de `render()`.

## Se der erro ao compilar
Abre https://fabricmc.net/develop , escolhe 1.21.1 e copia as versoes para o `gradle.properties`
(`yarn_mappings`, `loader_version`, `loom_version`, `fabric_api_version`).
