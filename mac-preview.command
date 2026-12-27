#!/bin/bash
set -eu
cd "$(dirname "$0")"
root=$PWD
profile="$root/target/mac-preview"
jar="$root/target/ets2-dashboard-web.jar"
pidfile="$profile/app.pid"
log="$profile/app.log"
url=http://127.0.0.1:25555
case "${LANG:-ru}" in ru*|C*) russian=1 ;; *) russian=0 ;; esac
say() { if (( russian )); then echo "$1"; else echo "$2"; fi; }
running() {
    [[ -f "$pidfile" ]] || return 1
    pid=$(cat "$pidfile")
    [[ "$pid" =~ ^[1-9][0-9]*$ ]] || return 1
    [[ "$(ps -ww -p "$pid" -o command= || true)" == *" -Dets2painelweb.home=$profile -jar $jar --dados-teste --porta=25555" ]]
}
stop_preview() {
    if ! running; then say "Приложение остановлено." "Preview is stopped."; return; fi
    kill -TERM "$pid"
    for ((i=0; i<50; i++)); do
        if ! running; then say "Приложение и сервер остановлены." "Preview and server stopped."; return; fi
        sleep 0.2
    done
    say "Не удалось дождаться остановки." "Timed out waiting for shutdown."
    exit 1
}
case "${1:-toggle}" in
    stop) stop_preview; exit ;;
    status) if running; then echo "PID $pid · $url"; else say "Остановлено" "Stopped"; fi; exit ;;
    toggle) if running; then stop_preview; exit; fi ;;
    start) if running; then echo "PID $pid · $url"; exit; fi ;;
    *) echo "Usage: ./mac-preview.command [start|stop|status]"; exit 2 ;;
esac
if lsof -nP -iTCP:25555 -sTCP:LISTEN; then
    say "Порт 25555 занят." "Port 25555 is in use."
    exit 1
fi
selected_jdk=
for jdk in "${JAVA_HOME:-}" "$(/usr/libexec/java_home -v 21 2>/dev/null || true)" \
    /opt/homebrew/opt/openjdk{,@21}/libexec/openjdk.jdk/Contents/Home \
    /usr/local/opt/openjdk{,@21}/libexec/openjdk.jdk/Contents/Home; do
    [[ -x "$jdk/bin/javac" ]] || continue
    version=$("$jdk/bin/javac" -version 2>&1)
    if [[ "$version" =~ ^javac[[:space:]]([0-9]+) ]] && (( BASH_REMATCH[1] >= 21 )); then
        selected_jdk="$jdk"
        break
    fi
done
if [[ -z "$selected_jdk" ]]; then
    say "Установите JDK 21 или новее." "Install JDK 21 or later."
    exit 1
fi
export JAVA_HOME="$selected_jdk" PATH="$selected_jdk/bin:$PATH"
if [[ ! -f "$jar" || pom.xml -nt "$jar" || -n "$(find src/main -newer "$jar" -print -quit)" ]]; then
    sh ./mvnw -DskipTests package
fi
mkdir -p "$profile/config"
cp config/keys.json "$profile/config/"
cp Ets2TestTelemetry.json "$profile/"
ln -sfn "$root/html" "$profile/html"
echo 'BroadcastUrl=' > "$profile/config/app.properties"
echo '{"bindIp":"127.0.0.1","ets2GamePath":"N/A","atsGamePath":"N/A","checkUpdatesOnStartup":false}' > "$profile/config/settings.json"
nohup "$JAVA_HOME/bin/java" "-Dets2painelweb.home=$profile" -jar "$jar" --dados-teste --porta=25555 > "$log" 2>&1 </dev/null &
pid=$!
echo "$pid" > "$pidfile"
for ((i=0; i<80; i++)); do
    kill -0 "$pid" 2>/dev/null || break
    if curl --noproxy '*' -fs --max-time 1 "$url/api/ets2/telemetry" >/dev/null &&
        lsof -nP -a -p "$pid" -iTCP:25555 -sTCP:LISTEN >/dev/null; then
        echo "PID $pid · $url"
        say "Для остановки откройте mac-preview.command ещё раз." "Open mac-preview.command again to stop."
        exit 0
    fi
    sleep 0.25
done
tail -20 "$log"
say "Не удалось подтвердить запуск. Журнал — $log" "Startup could not be verified. Log — $log"
exit 1
