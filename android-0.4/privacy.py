"""WhiteMAX 26.34.1 privacy options. Run after deletions.apply on a staging tree."""
from pathlib import Path


PRIVACY = 'Ldev/g4ytt/maxyou/preview/Privacy;'
APP = 'smali/one/me/android/OneMeApplication.smali'
MODS = 'smali/one/me/mods/Mods.smali'
MARK = 'smali_classes3/kb3.smali'
TYPING = 'smali/sdd.smali'
EVENTS = 'smali/x1a.smali'
DAILY = 'smali/one/me/android/DailyAnalyticsWorker.smali'


def apply(base: Path, work: Path):
    base, work = base.resolve(), work.resolve()
    if base == work or base in work.parents or work in base.parents:
        raise ValueError('Separate staging directory required')
    pending = {}

    def patch(name, anchor, replacement):
        target = (work / name).resolve()
        if work not in target.parents:
            raise ValueError('Unexpected output path: ' + name)
        src = (base / name).read_text(encoding='utf-8')
        # Application.onCreate also hosts the deleted-messages initializer.
        # Preserve its staged code across repeated applications of this module.
        if name == APP and target.is_file():
            src = target.read_text(encoding='utf-8')
            if src.count(replacement) == 1 and src.count(PRIVACY) == 1:
                return
        if src.count(anchor) != 1 or PRIVACY in src:
            raise ValueError('Unexpected WhiteMAX privacy hook in ' + name)
        pending[target] = src.replace(anchor, replacement)

    on_create = '    invoke-super {v0}, Landroid/app/Application;->onCreate()V'
    patch(APP, on_create, on_create + '\n\n'
          f'    invoke-static {{v0}}, {PRIVACY}->configure(Landroid/content/Context;)V')

    # Keep WhiteMAX's original noread/offline implementation, including its
    # existing preference as a fallback until migration has completed.
    get_bool = '    invoke-interface {v0, p0, v1}, Landroid/content/SharedPreferences;->getBoolean(Ljava/lang/String;Z)Z'
    patch(MODS, get_bool, get_bool + f"""

    move-result v0

    invoke-static {{p0, v0}}, {PRIVACY}->legacyFlag(Ljava/lang/String;Z)Z""")

    # The base groups READ_MESSAGE, READ_REACTION and SET_AS_UNREAD in kb3.
    # A user explicitly marking something unread must still be able to do so.
    mark = '    const-string v0, "noread"'
    patch(MARK, mark, """    iget-boolean v0, p0, Lkb3;->i:Z

    if-nez v0, :cond_noread

""" + mark)

    # Skip only the outbound typing indicator, before updating its throttle.
    # Incoming indicators, the composer and file transfers remain untouched.
    typing = '.method public final e(JLy70;)V\n    .locals 7'
    patch(TYPING, typing, typing + f"""

    invoke-static {{}}, {PRIVACY}->hideTyping()Z

    move-result v0

    if-eqz v0, :maxyou_typing

    return-void

    :maxyou_typing""")

    # The event type (v9) is already in a low register. p4 is the critical
    # flag and must be copied down before the non-range invoke.
    events = """.method public final h(Ljava/lang/String;Ljava/lang/String;Ljava/util/Map;Z)V
    .locals 23

    move-object/from16 v1, p0

    move-object/from16 v9, p1"""
    patch(EVENTS, events, events + f"""

    move/from16 v0, p4

    invoke-static {{v9, v0}}, {PRIVACY}->skipUiEvent(Ljava/lang/String;Z)Z

    move-result v0

    if-eqz v0, :maxyou_event

    return-void

    :maxyou_event""")

    # DailyAnalyticsWorker only collects a daily summary of Android permission
    # states. Reuse its success exit to avoid collecting anything or retrying.
    daily = '.method public final d()Lov9;\n    .locals 12'
    patch(DAILY, daily, daily + f"""

    invoke-static {{}}, {PRIVACY}->antiTracking()Z

    move-result v0

    if-nez v0, :goto_2""")

    for target, content in pending.items():
        if not target.is_file() or target.read_text(encoding='utf-8') != content:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(content, encoding='utf-8', newline='\n')
