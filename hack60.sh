#!/data/data/com.termux/files/usr/bin/bash

G="\e[32m"
C="\e[36m"
Y="\e[33m"
R="\e[31m"
W="\e[97m"
N="\e[0m"

SECONDS=0
clear

echo -e "${C}[*] BOOTING KERNEL OVERRIDE v9.4...${N}"
sleep 1
echo -e "${G}[+] MOUNTING VIRTUAL PROXY CHAIN... OK${N}"
sleep 0.8
echo -e "${Y}[!] TARGET LOCKED: 103.$((RANDOM%255)).$((RANDOM%255)).$((RANDOM%255))${N}"
sleep 1
echo ""

# FASA 1: Scan IP & Port (sampai saat ke-15)
echo -e "${C}=== PHASE 1: NETWORK & PORT SCANNING ===${N}"
while [ $SECONDS -lt 15 ]; do
    ip="$((RANDOM%223+1)).$((RANDOM%255)).$((RANDOM%255)).$((RANDOM%255))"
    port=$((RANDOM%65000+100))
    ms=$((RANDOM%90+10))
    if [ $((RANDOM%6)) -eq 0 ]; then
        echo -e "${G}[OPEN]${N}  $ip:$port  |  LATENCY: ${ms}ms  |  AUTH: VULNERABLE"
    else
        echo -e "${Y}[SCAN]${N}  $ip:$port  |  PKT: $((RANDOM%99999))  |  TIMEOUT"
    fi
    sleep 0.12
done

# FASA 2: Aliran Kod Hex & Nombor Rawak Laju (saat ke-15 hingga 32)
echo -e "\n${C}=== PHASE 2: BRUTE-FORCE & MEMORY DUMP ===${N}"
sleep 0.5
while [ $SECONDS -lt 32 ]; do
    hex=$(LC_ALL=C tr -dc 'A-F0-9' < /dev/urandom | head -c 24)
    num="$RANDOM$RANDOM$RANDOM"
    if [ $((RANDOM%10)) -eq 0 ]; then
        echo -e "${R}[WARN] FIREWALL DETECTED! RE-ROUTING NODE #$((RANDOM%999))...${N}"
        sleep 0.25
    else
        echo -e "${G}0x${hex}${N}  |  ${W}${num:0:12}${N}  |  INJECTING..."
        sleep 0.06
    fi
done

# FASA 3: Decrypt Fail Rawak (saat ke-32 hingga 48)
echo -e "\n${C}=== PHASE 3: DECRYPTING SECURE VAULT ===${N}"
sleep 0.5
prefixes=("sys" "core" "auth" "vault" "db" "net" "shadow" "kernel" "enc")
exts=("dat" "bin" "key" "db" "tar.gz" "enc" "log")
while [ $SECONDS -lt 48 ]; do
    f="${prefixes[$((RANDOM%9))]}_$((RANDOM%900+100)).${exts[$((RANDOM%7))]}"
    hash=$(LC_ALL=C tr -dc 'a-f0-9' < /dev/urandom | head -c 16)
    echo -e "${Y}[DECRYPT]${N} /var/root/${f} -> SHA256:${C}${hash}${N} ${G}[OK]${N}"
    sleep 0.25
done

# FASA 4: Extract Data & Progress Bar (saat ke-48 hingga 60)
echo -e "\n${C}=== PHASE 4: EXTRACTING PAYLOAD ===${N}"
for i in $(seq 1 25); do
    bar=$(printf "%-${i}s" "#" | tr ' ' '#')
    spd=$((RANDOM%450+120))
    printf "\r${G}[%-25s] %3d%%  |  %d MB/s${N}" "$bar" $((i*4)) "$spd"
    sleep 0.45
done

echo -e "\n\n${G}==============================================${N}"
echo -e "${G}   OPERATION COMPLETE - ALL ACCESS GRANTED    ${N}"
echo -e "${G}   TOTAL TIME: ${SECONDS}s | LOGS CLEARED     ${N}"
echo -e "${G}==============================================${N}"
