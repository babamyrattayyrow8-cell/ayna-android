"""Android-independent parsing for Aýna's Turkmen voice and text commands."""

import re


def remove_wake_word(text):
    """Remove the optional Ayna wake word while preserving the command."""
    return re.sub(r"(?i)^\s*(?:aýna|ayna)[,\s]*", "", text).strip()


def parse_alarm_time(text):
    match = re.search(r"(?<!\d)(\d{1,2})(?::(\d{2}))?(?!\d)", text)
    if not match:
        return None
    hour = int(match.group(1))
    minute = int(match.group(2) or 0)
    if hour > 23 or minute > 59:
        return None
    return hour, minute


def parse_command(text):
    """Return a simple command tuple so command parsing can be tested offline."""
    text = remove_wake_word(text)
    normalized = text.strip().lower()
    if normalized == "aşkim":
        return "reply", "How janym"
    if "sagat näçe" in normalized or normalized == "wagt":
        return "time", ""
    if "budilnik" in normalized or "oýan" in normalized:
        alarm = parse_alarm_time(normalized)
        return ("alarm", alarm) if alarm else ("alarm_help", "")
    if normalized.startswith("jaň et"):
        return "call", text.strip()[len("jaň et"):].strip()
    if normalized.startswith("jaň"):
        return "call", text.strip()[len("jaň"):].strip()
    if normalized.startswith("kontakt"):
        name = re.sub(r"(?i)^kontakty?\s*", "", text.strip()).strip()
        return "contact", name
    if normalized.startswith("sms"):
        match = re.match(r"(?is)^sms\s+(\+?[\d ()-]+)\s*:\s*(.+)$", text.strip())
        if match:
            return "sms", (match.group(1), match.group(2))
        return "sms_help", ""
    if any(word in normalized for word in ("zarýad", "batareýa")):
        return "battery", ""
    if any(word in normalized for word in ("internet", "wi-fi", "wifi")):
        return "network", ""
    if "ýagty" in normalized:
        if "peselt" in normalized:
            return "brightness", "down"
        if any(word in normalized for word in ("aç", "artdyr", "ýokar")):
            return "brightness", "up"
        return "brightness", "middle"
    if "yza geçir" in normalized or "öňki bölüme" in normalized:
        return "media_previous", ""
    if "öňe geçir" in normalized or "indiki bölüme" in normalized:
        return "media_next", ""
    if "mi video" in normalized or "multik çat" in normalized:
        return "app", ("com.miui.videoplayer", "Mi Video")
    if "mi music" in normalized or "aýdym aç" in normalized:
        return "app", ("com.miui.player", "Mi Music")
    if "kamera" in normalized:
        return "camera", ""
    if "galereýa" in normalized or "surat aç" in normalized:
        return "app", ("com.miui.gallery", "Galereýa")
    if normalized in ("ýok", "ýok sag bol"):
        return "reply", "Aý bolýar, özüň bilýäň."
    if any(word in normalized for word in ("kömek", "buýruklar")):
        return "help", ""
    return "unknown", ""
