"""Meldungen in der Sprache von Home Assistant, alles ausser Deutsch wird Englisch."""

_german = True


def use(language: str) -> None:
    global _german
    _german = language.lower().startswith("de")


def L(de: str, en: str) -> str:
    return de if _german else en
