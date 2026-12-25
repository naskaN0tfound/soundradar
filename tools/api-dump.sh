#!/usr/bin/env bash
# Writes the class names and public signatures of the game and of Fabric API that the mod touches.
# Used by CI while porting to a new Minecraft version, so renamed classes can be found without a
# decompiler: the output goes to the logs branch next to the build log.
set -u
OUT="${1:-ci/api}"
mkdir -p "$OUT"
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
FAB_JARS=$(find_jars 'net/fabricmc/fabric/api/client/rendering/v1/hud/HudElementRegistry.class')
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

dump "$OUT/mc-classes.txt" '^(net/minecraft/client/(gui|sounds|resources/sounds|input|player|multiplayer|renderer/RenderPipelines|KeyMapping|Camera|DeltaTracker|Minecraft|Options|main)|com/mojang/blaze3d/(pipeline|vertex|platform/InputConstants|systems|textures)|net/minecraft/(resources/Identifier|sounds|server/packs|network/chat/Component|world/phys/(Vec3|BlockHitResult|EntityHitResult)))' "$OUT/mc-api.txt"
dump "$OUT/fabric-classes.txt" '^net/fabricmc/fabric/api/(client/(rendering|keymapping|keybinding|command|event/lifecycle|screen|gametest)|resource)/' "$OUT/fabric-api.txt"
wc -l "$OUT"/*.txt
