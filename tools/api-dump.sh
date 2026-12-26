#!/usr/bin/env bash
# Writes the class names and public signatures of the game and of Fabric API that the mod touches.
# Used by CI while porting to a new Minecraft version, so renamed classes can be found without a
# decompiler: the output goes to the logs branch next to the build log.
set -u
OUT="${1:-ci/api}"
TARGET="${2:-}"
mkdir -p "$OUT"
if [ -n "$TARGET" ]; then
  ./gradlew -q -Pmc_target="$TARGET" :fabric-26:printCompileClasspath --console=plain 2>/dev/null | grep '^CP: ' | sed 's/^CP: //' > "$OUT/classpath.txt"
fi
ROOTS=("$HOME/.gradle" "$PWD/.gradle" "$PWD/fabric-26/.gradle" "$PWD/fabric-1.21.11/.gradle")

find_jars() { # $1 = entry that must be inside the jar
  for root in "${ROOTS[@]}"; do
    [ -d "$root" ] || continue
    find "$root" -name '*.jar' -size +100k 2>/dev/null
  done | sort -u | while read -r jar; do
    if unzip -Z1 "$jar" 2>/dev/null | grep -qx "$1"; then echo "$jar"; fi
  done
}

MC_JARS=$(find_jars 'net/minecraft/client/Minecraft.class')
if [ -s "$OUT/classpath.txt" ]; then
  FAB_JARS=$(grep 'fabric-api' "$OUT/classpath.txt" | grep -v 'fabric-loader')
else
  FAB_JARS=$(find_jars 'net/fabricmc/fabric/api/client/rendering/v1/hud/HudElementRegistry.class')
fi
LIB_JARS=$(for root in "${ROOTS[@]}"; do find "$root" -name 'datafixerupper*.jar' -o -name 'brigadier*.jar' -o -name 'jsr305*.jar' -o -name 'fabric-loader-*.jar' 2>/dev/null; done | sort -u)
echo "minecraft jars:"      >  "$OUT/jars.txt"; echo "$MC_JARS"  >> "$OUT/jars.txt"
echo "fabric api jars:"     >> "$OUT/jars.txt"; echo "$FAB_JARS" >> "$OUT/jars.txt"

CP=$(echo $MC_JARS $FAB_JARS $LIB_JARS | tr ' ' ':')

for jar in $MC_JARS; do unzip -Z1 "$jar" | grep '\.class$'; done | sort -u > "$OUT/mc-classes.txt"
for jar in $FAB_JARS; do unzip -Z1 "$jar" | grep '\.class$'; done | sort -u > "$OUT/fabric-classes.txt"

dump() { # $1 = class list file, $2 = regex, $3 = output
  grep -E "$2" "$1" | sed 's/\.class$//' | tr '/' '.' | sort -u > "$3.list"
  : > "$3"
  xargs -n 150 -a "$3.list" javap -public -cp "$CP" >> "$3" 2>&1
}

dump "$OUT/mc-classes.txt" '^(net/minecraft/client/(gui|sounds|resources/sounds|input|player|multiplayer|renderer/(RenderPipelines|pipeline|state/gui)|KeyMapping|Camera|DeltaTracker|Minecraft|Options|main)|com/mojang/blaze3d/(pipeline|vertex|platform/InputConstants|systems|textures)|net/minecraft/(resources/Identifier|sounds|server/packs|network/chat/Component|world/phys/(Vec3|BlockHitResult|EntityHitResult)))' "$OUT/mc-api.txt"
dump "$OUT/fabric-classes.txt" '^net/fabricmc/fabric/api/(client/(rendering|keymapping|keybinding|command|event/lifecycle|screen|gametest)|resource)/' "$OUT/fabric-api.txt"
# Everything public in the game and in Fabric API, compressed, to look any member up when porting.
grep -E '^(net/minecraft|com/mojang)/' "$OUT/mc-classes.txt" | grep -v 'package-info' | sed 's/\.class$//' | tr '/' '.' | sort -u > "$OUT/mc-all.list"
: > "$OUT/mc-api-full.txt"
xargs -n 200 -a "$OUT/mc-all.list" javap -public -cp "$CP" >> "$OUT/mc-api-full.txt" 2>&1
gzip -f "$OUT/mc-api-full.txt"
rm -f "$OUT/mc-all.list" "$OUT/mc-api.txt.list" "$OUT/fabric-api.txt.list"

# Private members too, for the classes the mod's mixins reach into (field and method names matter there).
: > "$OUT/mc-private.txt"
for c in net.minecraft.client.gui.GuiGraphicsExtractor net.minecraft.client.Camera \
         net.minecraft.client.resources.sounds.EntityBoundSoundInstance net.minecraft.client.gui.screens.options.OptionsSubScreen \
         net.minecraft.client.sounds.SoundEngine net.minecraft.client.multiplayer.MultiPlayerGameMode; do
  javap -p -cp "$CP" "$c" >> "$OUT/mc-private.txt" 2>&1
done
ls -la "$OUT"; wc -l "$OUT"/*.txt
