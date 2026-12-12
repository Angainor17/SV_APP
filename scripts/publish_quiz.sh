#!/usr/bin/env bash
#
# publish_quiz.sh — публикация квиза(ов) на svremya.su через MediaWiki API.
#
# Читает логин/пароль из local.properties (SVREMYA_WIKI_USER / SVREMYA_WIKI_PASSWORD),
# логинится, создаёт страницу Quiz:<название> с содержимым = сырой JSON файла.
#
# Использование:
#   scripts/publish_quiz.sh <quiz.json> [quiz2.json ...] [опции]
#
# Опции:
#   --title "Суффикс"   суффикс страницы после "Quiz:" (по умолчанию = поле title из JSON)
#   --force             перезаписать существующую страницу (иначе страница только создаётся)
#   --dry-run           только валидация, без сети
#   -h, --help          эта справка
#
# Примеры:
#   scripts/publish_quiz.sh docs/marxism-leninism/quiz-lenin-chto-delat.json
#   scripts/publish_quiz.sh new.json --title "Мой квиз" --force
#   scripts/publish_quiz.sh a.json b.json c.json
#
# Страница получает вид https://svremya.su/index.php?title=Quiz:Название_с_подчёркиваниями

set -euo pipefail

API="https://svremya.su/api.php"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
PROPERTIES="$ROOT_DIR/local.properties"
COOKIE_JAR="$(mktemp -t svremya_cookies.XXXXXX)"
trap 'rm -f "$COOKIE_JAR"' EXIT

# --- Цветной вывод --------------------------------------------------------
c_ok()   { printf "\033[32m%s\033[0m\n" "$*"; }
c_warn() { printf "\033[33m%s\033[0m\n" "$*"; }
c_err()  { printf "\033[31m%s\033[0m\n" "$*" >&2; }

# --- Разбор аргументов ----------------------------------------------------
FORCE=0
DRY_RUN=0
TITLE_OVERRIDE=""
FILES=()
while [ $# -gt 0 ]; do
  case "$1" in
    --force)   FORCE=1; shift ;;
    --dry-run) DRY_RUN=1; shift ;;
    --title)   TITLE_OVERRIDE="${2:?--title требует значения}"; shift 2 ;;
    -h|--help) sed -n '2,/^$/p' "$0" | sed 's/^# \?//'; exit 0 ;;
    --) shift; while [ $# -gt 0 ]; do FILES+=("$1"); shift; done ;;
    -*) c_err "Неизвестная опция: $1"; exit 2 ;;
    *)  FILES+=("$1"); shift ;;
  esac
done

if [ ${#FILES[@]} -eq 0 ]; then
  c_err "Не указан ни один файл. См. --help."
  exit 2
fi

command -v curl >/dev/null || { c_err "Нужен curl."; exit 1; }
command -v jq   >/dev/null || { c_err "Нужен jq.";   exit 1; }

# --- Чтение учётных данных из local.properties ---------------------------
if [ ! -f "$PROPERTIES" ]; then
  c_err "Не найден $PROPERTIES. Добавьте SVREMYA_WIKI_USER и SVREMYA_WIKI_PASSWORD."
  exit 1
fi
read_props() { grep -E "^$1=" "$PROPERTIES" | head -1 | cut -d= -f2-; }
WIKI_USER="$(read_props SVREMYA_WIKI_USER)"
WIKI_PASS="$(read_props SVREMYA_WIKI_PASSWORD)"
if [ -z "$WIKI_USER" ] || [ -z "$WIKI_PASS" ]; then
  c_err "В $PROPERTIES нет SVREMYA_WIKI_USER/SVREMYA_WIKI_PASSWORD."
  exit 1
fi

# --- Валидация одного файла ----------------------------------------------
# Возвращает суффикс标题 в $PAGE_SUFFIX через stdout.
validate_file() {
  local file="$1"
  if [ ! -f "$file" ]; then c_err "Файл не найден: $file"; return 1; fi
  if ! jq empty "$file" 2>/dev/null; then c_err "Невалидный JSON: $file"; return 1; fi

  local qcount
  qcount=$(jq '.questions | length' "$file")
  local bad
  bad=$(jq '[.questions[] | select((.answers // [] | map(select(.correct)) | length) != 1)] | length' "$file")
  if [ "${bad:-0}" != "0" ]; then
    c_err "$file: $bad вопрос(а) без ровно одного правильного ответа — отказ."
    return 1
  fi

  local theme
  theme=$(jq -r '.theme // empty' "$file")
  if [ -z "$theme" ]; then c_warn "$file: нет поля theme."; fi

  # Суффикс страницы: override или поле title из JSON.
  if [ -n "$TITLE_OVERRIDE" ]; then
    echo "$TITLE_OVERRIDE"
  else
    jq -r '.title // empty' "$file"
  fi
}

# --- Авторизация (modern flow) -------------------------------------------
do_login() {
  # 1. logintoken
  local login_token
  login_token=$(curl -s -c "$COOKIE_JAR" -b "$COOKIE_JAR" \
    "$API?action=query&meta=tokens&type=login&format=json" \
    | jq -r '.query.tokens.logintoken')
  if [ -z "$login_token" ]; then c_err "Не получен logintoken."; return 1; fi

  # 2. login
  local res
  res=$(curl -s -c "$COOKIE_JAR" -b "$COOKIE_JAR" "$API?action=login&format=json" \
    --data-urlencode "lgname=$WIKI_USER" \
    --data-urlencode "lgpassword=$WIKI_PASS" \
    --data-urlencode "lgtoken=$login_token")
  local result
  result=$(echo "$res" | jq -r '.login.result // "ERR"')
  if [ "$result" != "Success" ]; then
    c_err "Логин не удалён (result=$result): $(echo "$res" | jq -c '.login // .')"
    return 1
  fi
  c_ok "Вход: $(echo "$res" | jq -r '.login.lgusername') (id=$(echo "$res" | jq -r '.login.lguserid'))"
}

# --- CSRF-токен ----------------------------------------------------------
get_csrf() {
  curl -s -b "$COOKIE_JAR" "$API?action=query&meta=tokens&type=csrf&format=json" \
    | jq -r '.query.tokens.csrftoken'
}

# --- Публикация одного квиза ---------------------------------------------
publish_one() {
  local file="$1"
  local suffix="$2"
  if [ -z "$suffix" ]; then c_err "$file: пустой заголовок — пропуск."; return 1; fi

  local title="Quiz:$suffix"
  local page="${title// /_}"
  local url="https://svremya.su/index.php?title=$page"
  local qcount
  qcount=$(jq '.questions | length' "$file")

  if [ "$DRY_RUN" -eq 1 ]; then
    printf "  %-40s Q=%-3s → %s\n" "$title" "$qcount" "[dry-run] $url"
    return 0
  fi

  local csrf
  csrf="$(get_csrf)"
  if [ -z "$csrf" ]; then c_err "Нет csrf-токена (сессия истекла?)."; return 1; fi

  local edit_args=(-s -b "$COOKIE_JAR" "$API?action=edit&format=json"
    --data-urlencode "title=$title"
    --data-urlencode "text=$(cat "$file")"
    --data-urlencode "token=$csrf"
    --data-urlencode "summary=Квиз для SV APP ($(basename "$file"))"
    --data-urlencode "bot=1")
  if [ "$FORCE" -eq 1 ]; then
    : # без createonly → перезапись
  else
    edit_args+=(--data-urlencode "createonly=1")
  fi

  local res
  res=$(curl "${edit_args[@]}")
  local status
  status=$(echo "$res" | jq -r '.edit.result // (.error.code // "ERR")')

  if [ "$status" = "articleexists" ]; then
    c_warn "$title — уже существует (используйте --force для перезаписи)."
    printf "  %s\n" "$url"
    return 0
  fi
  if [ "$status" != "Success" ]; then
    c_err "$title: сбой ($status): $(echo "$res" | jq -c '.error // .edit // .')"
    return 1
  fi

  # Readback: проверяем число вопросов
  local rb_q
  rb_q=$(curl -s "$API?action=parse&page=$page&prop=wikitext&format=json" \
    | jq -r '.parse.wikitext["*"]' 2>/dev/null | jq '.questions|length' 2>/dev/null || echo "?")
  if [ "$rb_q" = "$qcount" ]; then
    c_ok "$title — OK (Q=$qcount, readback совпал)"
  else
    c_warn "$title — загружено, но readback Q=$rb_q (ожидался $qcount). Проверьте: $url"
  fi
  printf "  %s\n" "$url"
}

# --- Основной поток -------------------------------------------------------
echo "Файлы: ${FILES[*]}"
if [ "$DRY_RUN" -eq 1 ]; then c_warn "DRY-RUN: без сети, только валидация."; fi

# 1. Валидация всех файлов (до сети — быстро падаем на битых)
declare -a SUFFIXES
for f in "${FILES[@]}"; do
  s="$(validate_file "$f")" || exit 1
  SUFFIXES+=("$s")
done
c_ok "Валидация: ${#FILES[@]} файл(а/ов) прошли проверку схемы."

if [ "$DRY_RUN" -eq 1 ]; then
  for i in "${!FILES[@]}"; do publish_one "${FILES[$i]}" "${SUFFIXES[$i]}"; done
  exit 0
fi

# 2. Логин (один раз на все файлы)
do_login || exit 1

# 3. Публикация
fail=0
for i in "${!FILES[@]}"; do
  publish_one "${FILES[$i]}" "${SUFFIXES[$i]}" || fail=1
done

if [ "$fail" -ne 0 ]; then c_err "Были ошибки — см. выше."; exit 1; fi
c_ok "Готово."
