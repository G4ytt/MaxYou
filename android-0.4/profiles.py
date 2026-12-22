"""Connect the installed client settings controller to the native account controls."""
from pathlib import Path
C = 'Lone/me/settings/SettingsListScreen;'
UI = 'Ldev/g4ytt/maxyou/preview/SettingsActivity'
CTL = 'Lcom/bluelinelabs/conductor/Controller;'

def once(s, old, new):
    if s.count(old)!=1: raise ValueError('Unexpected settings layout: '+old)
    return s.replace(old,new)

def apply(base:Path, work:Path):
    path='smali_classes3/one/me/settings/SettingsListScreen.smali'
    text=(base/path).read_text(encoding='utf8')
    text=once(text,'# interfaces\n','# interfaces\n.implements '+UI+'$ProfileHost;\n')
    parent='    invoke-super {p0, p1, p2, p3}, '+CTL+'->onActivityResult(IILandroid/content/Intent;)V'
    # Re-check the active profile and native limits after returning. No account data
    # crosses the Activity boundary. Existing request codes keep their own routing.
    text=once(text,parent,parent+"""
    const/16 v0, 0x4d59
    if-ne p1, v0, :maxyou_other
    const/4 v0, -0x1
    if-ne p2, v0, :maxyou_check_switch
    invoke-virtual {p0}, Lone/me/settings/SettingsListScreen;->x1()Luzg;
    move-result-object v0
    invoke-virtual {v0}, Luzg;->f1()Lrxb;
    move-result-object v0
    invoke-virtual {v0}, Lrxb;->f()Z
    move-result v1
    if-nez v1, :maxyou_closed
    invoke-virtual {v0}, Lrxb;->e()Z
    move-result v0
    if-eqz v0, :maxyou_closed
    sget-object v0, Lhzg;->q:Lhzg;
    iget-wide v1, v0, Lhzg;->a:J
    invoke-virtual {p0, v1, v2}, Lone/me/settings/SettingsListScreen;->e(J)V
    return-void
    :maxyou_check_switch
    const/4 v0, 0x1
    if-ne p2, v0, :maxyou_closed
    invoke-virtual {p0}, Lone/me/settings/SettingsListScreen;->x1()Luzg;
    move-result-object v0
    invoke-virtual {v0}, Luzg;->f1()Lrxb;
    move-result-object v0
    invoke-virtual {v0}, Lrxb;->f()Z
    move-result v0
    if-eqz v0, :maxyou_closed
    invoke-direct {p0}, Lone/me/settings/SettingsListScreen;->maxyouProfiles()V
    :maxyou_closed
    return-void
    :maxyou_other
""")
    text+="""
.method public final openMaxYou()V
    .locals 4

    invoke-virtual {p0}, Lcom/bluelinelabs/conductor/Controller;->getActivity()Landroid/app/Activity;
    move-result-object v0
    if-eqz v0, :maxyou_end
    invoke-virtual {p0}, Lone/me/settings/SettingsListScreen;->x1()Luzg;
    move-result-object v1
    invoke-virtual {v1}, Luzg;->f1()Lrxb;
    move-result-object v1
    invoke-virtual {v1}, Lrxb;->e()Z
    move-result v2
    invoke-virtual {v1}, Lrxb;->f()Z
    move-result v3
    invoke-static {v0, v2, v3}, Ldev/g4ytt/maxyou/preview/SettingsActivity;->fromProfile(Landroid/content/Context;ZZ)Landroid/content/Intent;
    move-result-object v0
    const/16 v1, 0x4d59
    invoke-virtual {p0, v0, v1}, Lcom/bluelinelabs/conductor/Controller;->startActivityForResult(Landroid/content/Intent;I)V
    :maxyou_end
    return-void
.end method

.method private final maxyouProfiles()V
    .locals 12

    move-object v1, p0
    :maxyou_find_main
    invoke-virtual {v1}, Lcom/bluelinelabs/conductor/Controller;->getParentController()Lcom/bluelinelabs/conductor/Controller;
    move-result-object v1
    if-eqz v1, :maxyou_missing
    instance-of v0, v1, Lone/me/main/MainScreen;
    if-eqz v0, :maxyou_find_main
    check-cast v1, Lone/me/main/MainScreen;
    const/4 v0, 0x0
    const/4 v2, 0x1
"""
    # Use the same switcher presentation as the native long press on Settings.
    native=(base/'smali/f9a.smali').read_text(encoding='utf8')
    begin=native.index('    sget-object p0, Lone/me/sdk/bottomsheet/BottomSheetWidget;')
    end=native.index('    return v2',begin)
    # The derived block uses p0 as scratch and v1 as a router. Allocate distinct
    # registers for both logical arguments and leave v0..v9 just as in f9a.
    show=native[begin:end].replace('p1','v10').replace('p0','v11')
    text+='    move-object v10, v1\n'+show+"""    return-void
    :maxyou_missing
    invoke-virtual {p0}, Lcom/bluelinelabs/conductor/Controller;->getActivity()Landroid/app/Activity;
    move-result-object v0
    invoke-static {v0}, Ldev/g4ytt/maxyou/preview/SettingsActivity;->switchHint(Landroid/content/Context;)V
    return-void
.end method
"""
    dest=work/path
    if dest.read_text(encoding='utf8')!=text:dest.write_text(text,encoding='utf8',newline='\n')
