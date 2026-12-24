#!/usr/bin/env bash
# Generates the four responsive widget layouts from one card spec.
#
# RemoteViews can't use <include> (every targeted view needs a unique id, and an
# included layout repeats the ids inside it), so each card has to be spelled out
# in full in every layout. That's ~2500 lines of near-identical XML by hand; this
# emits it instead so the four sizes can't drift apart.
set -euo pipefail

# Resolved relative to this script, so it works from any checkout.
RES="$(cd "$(dirname "${BASH_SOURCE[0]}")/../android/app/src/main/res/layout" && pwd)"
# System font families, NOT the bundled @font/... resources.
#
# The widget host (the launcher) inflates these layouts in its own process and
# silently ignores an app font resource: android:fontFamily="@font/jetbrains_
# mono_extrabold" renders as the default sans with nothing logged — the same
# class of silent failure as the style="@style/..." note in every layout
# header. Verified on-device by swapping the title to "monospace" and one label
# to "serif": both applied immediately, while every @font/... reference did not,
# whether it pointed at a <font-family> xml or straight at a .ttf.
#
# So the widget keeps the app HUD's type PAIRING rather than its exact faces: a
# monospace for every value (tabular digits, terminal feel) and a condensed sans
# for labels, standing in for JetBrains Mono and Chakra Petch. Matching the
# faces exactly would mean rendering every string to a bitmap and setting it
# with setImageViewBitmap — possible, but a much larger machine, and it fights
# the sized-RemoteViews setup since every size variant ships its own copy.
MONO="monospace"
DISP="sans-serif-condensed"
SEGMENTS=10

# ---- helpers ----------------------------------------------------------------

# indent <n>  — indents stdin by n spaces, leaving blank lines blank.
indent() { awk -v n="$1" 'BEGIN{p=sprintf("%*s",n,"")} {if ($0 ~ /^[[:space:]]*$/) print ""; else print p $0}'; }

# mul <a> <b> — float multiply, trimmed to at most 1 decimal.
mul() { awk -v a="$1" -v b="$2" 'BEGIN{v=a*b; s=sprintf("%.1f",v); sub(/\.0$/,"",s); print s}'; }

# add <a> <b>
add() { awk -v a="$1" -v b="$2" 'BEGIN{v=a+b; s=sprintf("%.1f",v); sub(/\.0$/,"",s); print s}'; }

# S <key> — reads a value out of the current size profile (assoc array SZ).
S() { printf '%s' "${SZ[$1]}"; }

header() { # $1 = description
cat <<EOF
<?xml version="1.0" encoding="utf-8"?>
<!-- GENERATED-STYLE LAYOUT — read this before hand-editing.

$1

     Two constraints shape this file:

     1. No style="@style/..." references. A custom app-defined style silently
        breaks RemoteViews inflation on this device's launcher (HyperOS);
        framework styles, @font/... resources and plain inline attributes are
        all fine. Every text attribute is therefore inlined.
     2. No <include>. RemoteViews addresses views by id, and an included layout
        would repeat the ids inside it, so each card is written out in full.
        The four widget_*.xml layouts are near-identical as a result — change
        one, change the others.

     Meters are $SEGMENTS equal FrameLayout cells rather than a ProgressBar.
     RemoteViews can't retint a progressDrawable, so a ProgressBar needs one
     stacked copy per severity colour plus visibility juggling, while a cell's
     colour is a plain setBackgroundColor away. It also reads better at this
     size: a terminal level meter rather than a smooth bar.

     Plain <View> is not on the RemoteViews allow-list, so spacers, meter cells
     and the window dots are all zero-content FrameLayouts.
-->
EOF
}

# ---- meter ------------------------------------------------------------------

meter() { # $1 = id prefix
  local p="$1" i margin cells=""
  for ((i = 0; i < SEGMENTS; i++)); do
    margin=""
    if ((i < SEGMENTS - 1)); then
      margin=$'\n        android:layout_marginEnd="1dp"'
    fi
    cells+="    <FrameLayout
        android:id=\"@+id/${p}_seg${i}\"
        android:layout_width=\"0dp\"
        android:layout_height=\"$(S seg)dp\"
        android:layout_weight=\"1\"${margin}
        android:background=\"@color/widget_track\" />
"
    ((i < SEGMENTS - 1)) && cells+=$'\n'
  done
  cat <<EOF
<LinearLayout
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:orientation="horizontal">

${cells%$'\n'}
</LinearLayout>
EOF
}

# ---- card -------------------------------------------------------------------
# Fields come in via the C_* globals set by set_card.
card() {
  local p="$C_P" vsize="$C_VSIZE" unit="" badge_or_meter="" sub="" margin_end="$1"

  if [[ -n "$C_UNIT" ]]; then
    unit="

    <TextView
        android:id=\"@+id/${p}_unit\"
        android:layout_width=\"wrap_content\"
        android:layout_height=\"wrap_content\"
        android:layout_marginStart=\"1dp\"
        android:layout_marginBottom=\"1dp\"
        android:fontFamily=\"$MONO\"
        android:includeFontPadding=\"false\"
        android:text=\"$C_UNIT\"
        android:textColor=\"@color/$C_UNIT_COLOR\"
        android:textSize=\"$(S unit)sp\" />"
  fi

  if [[ -n "$C_BADGE" ]]; then
    badge_or_meter=$(cat <<EOF
<TextView
    android:id="@+id/${p}_badge"
    android:layout_width="wrap_content"
    android:layout_height="wrap_content"
    android:background="@drawable/widget_badge_dim"
    android:fontFamily="$DISP"
    android:letterSpacing="0.04"
    android:paddingLeft="4dp"
    android:paddingTop="1dp"
    android:paddingRight="4dp"
    android:paddingBottom="1dp"
    android:singleLine="true"
    android:text="$C_BADGE"
    android:textAllCaps="true"
    android:textColor="@color/widget_text_400"
    android:textStyle="bold"
    android:textSize="$(S badge)sp" />
EOF
)
  else
    badge_or_meter=$(meter "$p")
  fi

  if [[ -n "$C_SUB" && "$(S sub)" != "0" ]]; then
    sub=$(cat <<EOF
<TextView
    android:id="@+id/${p}_sub"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:layout_marginTop="$(S sub_gap)dp"
    android:ellipsize="end"
    android:fontFamily="$MONO"
    android:singleLine="true"
    android:text="$C_SUB"
    android:textColor="@color/widget_text_600"
    android:textSize="$(S sub)sp" />
EOF
)
  fi

  local me=""
  [[ -n "$margin_end" ]] && me=$'\n    android:layout_marginEnd="'"$margin_end"$'dp"'

  {
    cat <<EOF
<LinearLayout
    android:id="@+id/card_${p}"
    android:layout_width="0dp"
    android:layout_height="match_parent"${me}
    android:layout_weight="1"
    android:background="@drawable/widget_card_bg"
    android:orientation="vertical"
    android:padding="$(S card_pad)dp">

EOF
    cat <<EOF | indent 4
<TextView
    android:id="@+id/${p}_label"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:ellipsize="end"
    android:fontFamily="$DISP"
    android:letterSpacing="0.07"
    android:singleLine="true"
    android:text="$C_LABEL"
    android:textAllCaps="true"
    android:textColor="@color/widget_text_500"
    android:textStyle="bold"
    android:textSize="$(S label)sp" />

<!-- The two weighted spacers either side of the value split whatever height
     the row ends up with, so the number sits centred between the label and
     the meter at 4x5 and the gaps collapse to nothing at 2x1. -->
<FrameLayout
    android:layout_width="match_parent"
    android:layout_height="0dp"
    android:layout_weight="1" />

<LinearLayout
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:layout_marginTop="$(S value_gap)dp"
    android:gravity="bottom"
    android:orientation="horizontal">

    <TextView
        android:id="@+id/${p}_num"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:fontFamily="$MONO"
        android:includeFontPadding="false"
        android:text="$C_VALUE"
        android:textColor="@color/widget_text_100"
        android:textStyle="bold"
        android:textSize="${vsize}sp" />${unit}
</LinearLayout>

<FrameLayout
    android:layout_width="match_parent"
    android:layout_height="0dp"
    android:layout_weight="1" />

${badge_or_meter}
EOF
    if [[ -n "$sub" ]]; then
      printf '\n'
      printf '%s\n' "$sub" | indent 4
    fi
    printf '</LinearLayout>\n'
  }
}

# set_card <prefix> <label> <value> <unit> <unit_color> <sub> <badge> <value_scale>
set_card() {
  C_P="$1"; C_LABEL="$2"; C_VALUE="$3"; C_UNIT="$4"
  C_UNIT_COLOR="${5:-widget_text_500}"; C_SUB="$6"; C_BADGE="$7"
  C_VSIZE=$(mul "$(S value)" "${8:-1}")
}

# ---- rows -------------------------------------------------------------------

card_row() { # $1 = "first"|"" ; remaining args = card spec names
  local first="$1"; shift
  local specs=("$@") top="" i n=$#
  [[ -z "$first" ]] && top=$'\n            android:layout_marginTop="'"$(S gap)"$'dp"'
  cat <<EOF
        <LinearLayout
            android:layout_width="match_parent"
            android:layout_height="0dp"${top}
            android:layout_weight="1"
            android:orientation="horizontal">

EOF
  for ((i = 0; i < n; i++)); do
    "${specs[i]}"
    local me=""
    ((i < n - 1)) && me="$(S gap)"
    card "$me" | indent 12
    printf '\n'
  done
  printf '        </LinearLayout>\n'
}

# ---- title bar --------------------------------------------------------------

titlebar() { # $1 = title text ("" = none)
  local title="$1" i name dots="" title_view="" margin
  local names=(close min max)
  for ((i = 0; i < 3; i++)); do
    name="${names[i]}"
    margin=""
    ((i < 2)) && margin=$'\n                android:layout_marginEnd="'"$(S dot_gap)"$'dp"'
    dots+="            <FrameLayout
                android:layout_width=\"$(S dot)dp\"
                android:layout_height=\"$(S dot)dp\"${margin}
                android:background=\"@drawable/widget_dot_${name}\" />
"
    ((i < 2)) && dots+=$'\n'
  done

  if [[ -n "$title" ]]; then
    title_view="
        <TextView
            android:layout_width=\"wrap_content\"
            android:layout_height=\"wrap_content\"
            android:layout_gravity=\"center\"
            android:fontFamily=\"$MONO\"
            android:singleLine=\"true\"
            android:text=\"$title\"
            android:textColor=\"@color/widget_text_400\"
            android:textStyle=\"bold\"
            android:textSize=\"$(S title)sp\" />
"
  fi

  cat <<EOF
    <!-- Title bar. The three dots are macOS window furniture, deliberately
         decorative: a home-screen widget has nothing to close or minimise.
         The one live affordance is the refresh button; tapping anywhere else
         opens the app. -->
    <FrameLayout
        android:layout_width="match_parent"
        android:layout_height="$(S titlebar)dp"
        android:background="@drawable/widget_titlebar">
${title_view}
        <LinearLayout
            android:layout_width="match_parent"
            android:layout_height="match_parent"
            android:gravity="center_vertical"
            android:orientation="horizontal"
            android:paddingLeft="$(S titlebar_pad)dp"
            android:paddingRight="$(S titlebar_pad)dp">

${dots%$'\n'}

            <FrameLayout
                android:layout_width="0dp"
                android:layout_height="1dp"
                android:layout_weight="1" />

            <ImageButton
                android:id="@+id/widget_refresh_btn"
                android:layout_width="$(S refresh)dp"
                android:layout_height="$(S refresh)dp"
                android:background="@android:color/transparent"
                android:contentDescription="@string/widget_refresh_label"
                android:padding="1dp"
                android:scaleType="fitCenter"
                android:src="@drawable/ic_widget_refresh" />
        </LinearLayout>
    </FrameLayout>
EOF
}

# ---- shell / identity block -------------------------------------------------

shell_row() { # $1 key  $2 id  $3 value  $4 top-margin?
  local top=""
  [[ -n "${4:-}" ]] && top=$'\n    android:layout_marginTop="'"$(S shell_gap)"$'dp"'
  cat <<EOF
<LinearLayout
    android:layout_width="match_parent"
    android:layout_height="wrap_content"${top}
    android:baselineAligned="true"
    android:orientation="horizontal">

    <TextView
        android:layout_width="$(S shell_key_w)dp"
        android:layout_height="wrap_content"
        android:fontFamily="$DISP"
        android:letterSpacing="0.05"
        android:singleLine="true"
        android:text="$1"
        android:textAllCaps="true"
        android:textColor="@color/widget_text_700"
        android:textStyle="bold"
        android:textSize="$(S shell_key)sp" />

    <TextView
        android:id="@+id/$2"
        android:layout_width="0dp"
        android:layout_height="wrap_content"
        android:layout_weight="1"
        android:ellipsize="end"
        android:fontFamily="$MONO"
        android:singleLine="true"
        android:text="$3"
        android:textColor="@color/widget_text_300"
        android:textSize="$(S shell_val)sp" />
</LinearLayout>
EOF
}

shell_prompt_line() {
  cat <<EOF
<!-- Prompt line, with the last-refresh clock right-aligned on it. The widget
     ticks about every 30s, so "is this number stale?" is a real question and
     the answer may as well live where a shell would print it. -->
<LinearLayout
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:baselineAligned="true"
    android:orientation="horizontal">

    <TextView
        android:layout_width="0dp"
        android:layout_height="wrap_content"
        android:layout_weight="1"
        android:ellipsize="end"
        android:fontFamily="$MONO"
        android:singleLine="true"
        android:text="@string/widget_shell_prompt"
        android:textColor="@color/widget_green_text"
        android:textSize="$(S shell_prompt)sp" />

    <TextView
        android:id="@+id/widget_synced_at"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginStart="6dp"
        android:fontFamily="$MONO"
        android:singleLine="true"
        android:text="--:--:--"
        android:textColor="@color/widget_text_700"
        android:textSize="$(S shell_prompt)sp" />
</LinearLayout>
EOF
}

divider() { # $1 = vertical margin
  cat <<EOF
        <FrameLayout
            android:layout_width="match_parent"
            android:layout_height="1dp"
            android:layout_marginTop="$1dp"
            android:layout_marginBottom="$1dp"
            android:background="@color/widget_card_border" />
EOF
}

# ---- document ---------------------------------------------------------------

open_doc() {
  cat <<'EOF'
<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:id="@+id/widget_root"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="@drawable/widget_window">

    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:orientation="vertical">

EOF
}

close_doc() {
  cat <<'EOF'
    </LinearLayout>
</FrameLayout>
EOF
}

open_content() {
  cat <<EOF
    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="0dp"
        android:layout_weight="1"
        android:orientation="vertical"
        android:padding="$(S pad)dp">

EOF
}
close_content() { printf '    </LinearLayout>\n'; }

# ---- card specs -------------------------------------------------------------

c_ram()  { set_card ram  "@string/widget_label_ram" "68"     "%"  widget_blue_text "10.8 / 16GB"    ""            1;    }
c_disk() { set_card disk "@string/widget_label_disk" "74"     "%"  ""               "190 / 256GB"    ""            1;    }
c_temp() { set_card temp "@string/widget_label_temp" "31.4"   "°C" ""               "@string/widget_sub_temp"        ""            1;    }
c_batt() { set_card batt "@string/widget_label_batt" "71"     "%"  ""               "4850 mAh"       ""            1;    }
c_run()  { set_card run  "@string/widget_label_run" "04:12"  ""   ""               "@string/widget_sub_remaining"      "@string/widget_badge_discharging" 0.88; }
c_volt() { set_card volt "@string/widget_label_volt" "3.82"   "V"  ""               "412 mA"         ""            1;    }
c_down() { set_card down "@string/widget_label_down" "1.24"   "GB" widget_blue_text "@string/widget_sub_today_down"       ""            1;    }
c_up()   { set_card up   "@string/widget_label_up" "184"    "MB" ""               "@string/widget_sub_today_up"       ""            1;    }
c_upt()  { set_card upt  "@string/widget_label_upt" "2d 04h" ""   ""               "02:14:33"       ""            0.76; }

row_os()  { shell_row "os"  widget_os_value     "Android 16 Baklava · API 36" "${1:-}"; }
row_dev() { shell_row "dev" widget_device_value "POCO F8 Ultra"               "${1:-}"; }
row_soc() { shell_row "soc" widget_soc_value    "Snapdragon 8 Elite Gen 5"    "${1:-}"; }

# ---- size profiles ----------------------------------------------------------

declare -A SZ

profile_full() {
  SZ=( [titlebar]=28 [titlebar_pad]=10 [dot]=9 [dot_gap]=5 [title]=10.5 [refresh]=17
       [shell_prompt]=9 [shell_key]=8.5 [shell_val]=9.5 [shell_key_w]=26 [shell_gap]=2
       [card_pad]=7 [label]=9 [value]=25 [unit]=9 [sub]=8 [badge]=7.5
       [value_gap]=2 [sub_gap]=3 [seg]=4 [gap]=4 [pad]=10 )
}
profile_medium() {
  SZ=( [titlebar]=26 [titlebar_pad]=9 [dot]=8 [dot_gap]=4.5 [title]=10 [refresh]=16
       [shell_prompt]=8.5 [shell_key]=8 [shell_val]=9 [shell_key_w]=24 [shell_gap]=2
       [card_pad]=6 [label]=8.5 [value]=21 [unit]=8.5 [sub]=7.5 [badge]=7
       [value_gap]=2 [sub_gap]=2 [seg]=3 [gap]=3 [pad]=8 )
}
profile_compact() {
  SZ=( [titlebar]=22 [titlebar_pad]=8 [dot]=7 [dot_gap]=4 [title]=9 [refresh]=14
       [shell_prompt]=8 [shell_key]=7.5 [shell_val]=8.5 [shell_key_w]=22 [shell_gap]=1
       [card_pad]=6 [label]=8.5 [value]=22 [unit]=9 [sub]=7.5 [badge]=7
       [value_gap]=2 [sub_gap]=2 [seg]=3 [gap]=3 [pad]=7 )
}
profile_nano() {
  SZ=( [titlebar]=0 [titlebar_pad]=0 [dot]=0 [dot_gap]=0 [title]=0 [refresh]=0
       [shell_prompt]=0 [shell_key]=0 [shell_val]=0 [shell_key_w]=0 [shell_gap]=0
       [card_pad]=5 [label]=8 [value]=16 [unit]=8 [sub]=0 [badge]=6.5
       [value_gap]=1 [sub_gap]=0 [seg]=3 [gap]=3 [pad]=6 )
}

# ---- emit -------------------------------------------------------------------

out() { local f="$RES/$1"; shift; "$@" > "$f"; printf '%s: %s lines\n' "$(basename "$f")" "$(wc -l < "$f")"; }

gen_full() {
  profile_full
  header "     LARGEST variant, shown from roughly 4x5 cells up. Title bar, the full
     three-line device_info.sh identity block, then all nine metric tiles."
  open_doc
  {
  titlebar "device_info.sh"
  printf '\n'
  open_content
  { shell_prompt_line; printf '\n'; row_os top; printf '\n'; row_dev top; printf '\n'; row_soc top; } | indent 8
  printf '\n'
  divider "$(add "$(S gap)" 2)"
  printf '\n'
  card_row first c_ram c_disk c_temp
  printf '\n'
  card_row "" c_batt c_run c_volt
  printf '\n'
  card_row "" c_down c_up c_upt
  close_content
  } | indent 4
  close_doc
}

gen_medium() {
  profile_medium
  header "     MEDIUM variant, roughly 4x3 to 4x4 cells. Drops the shell prompt line
     and the two least-urgent metrics rather than squeezing nine tiles into
     a shorter window."
  open_doc
  {
  titlebar "device_info.sh"
  printf '\n'
  open_content
  { row_os; printf '\n'; row_dev top; printf '\n'; row_soc top; } | indent 8
  printf '\n'
  divider "$(add "$(S gap)" 1)"
  printf '\n'
  card_row first c_ram c_disk c_temp
  printf '\n'
  card_row "" c_batt c_run c_down
  close_content
  } | indent 4
  close_doc
}

gen_compact() {
  profile_compact
  header "     COMPACT variant, roughly 2x2 to 3x2 cells. Keeps the window chrome and
     one device line for identity, then the four headline metrics."
  open_doc
  {
  titlebar "device_info.sh"
  printf '\n'
  open_content
  row_dev | indent 8
  printf '\n'
  divider "$(S gap)"
  printf '\n'
  card_row first c_ram c_disk
  printf '\n'
  card_row "" c_batt c_temp
  close_content
  } | indent 4
  close_doc
}

gen_nano() {
  profile_nano
  header "     SMALLEST variant, for one-cell-tall strips (2x1 through 4x1). A title
     bar would eat a third of the height here, so the chrome is dropped and
     the whole surface is three readable numbers. No refresh button either:
     tapping opens the app, and the ~30s tick keeps the values current."
  open_doc
  {
  open_content
  card_row first c_ram c_disk c_batt
  close_content
  } | indent 4
  close_doc
}

out widget_full.xml    gen_full
out widget_medium.xml  gen_medium
out widget_compact.xml gen_compact
out widget_nano.xml    gen_nano
