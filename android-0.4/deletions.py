"""Read the same incoming text rows the stock delete handler is about to remove.
The original event, database operation and its result stay unchanged.
"""
from pathlib import Path

J = 'Ldev/g4ytt/maxyou/preview/DeletedMessages'
MODEL = 'Lone/me/messages/list/loader/MessageModel;'


def replace_one(src, old, new):
    if src.count(old) != 1:
        raise ValueError('WhiteMAX deletion hook mismatch: ' + old)
    return src.replace(old, new)


def apply(base: Path, work: Path):
    base, work = base.resolve(), work.resolve()
    if base == work or base in work.parents or work in base.parents:
        raise ValueError('Separate staging directory required')
    pending = {}

    def read(file):
        return (base / file).read_text(encoding='utf-8')

    def after(file, old, extra):
        pending[file] = replace_one(read(file), old, old + '\n\n' + extra)

    # Initialise optional storage on cold start as well as when preferences change.
    after('smali/one/me/android/OneMeApplication.smali',
          '    invoke-super {v0}, Landroid/app/Application;->onCreate()V',
          f'    invoke-static {{v0}}, {J};->configure(Landroid/content/Context;)V')
    after('smali_classes2/one/me/android/logout/LogoutScreen.smali',
          '    invoke-direct {p0, p1}, Landroid/widget/FrameLayout;-><init>(Landroid/content/Context;)V',
          f'    invoke-static {{}}, {J};->clear()V')

    # Only the regular server notification can opt into copying rows. hcc.f is
    # isTtl. Other call sites use the stock signature, which always opts out.
    tx = 'smali_classes3/tx4.smali'
    old = """    iget-object v0, v0, Lhcc;->e:[J

    sget-object v1, Lst5;->e:Lst5;

    invoke-virtual {p0, p1, v0, v1}, Licc;->b(Lv33;[JLst5;)V"""
    pending[tx] = replace_one(read(tx), old, """    iget-boolean v6, v0, Lhcc;->f:Z

""" + old.replace('v0, v1}, Licc;->b(Lv33;[JLst5;)V',
                  'v0, v1, v6}, Licc;->maxyouDelete(Lv33;[JLst5;Z)V'))

    icc = 'smali_classes3/icc.smali'
    sig = '.method public final b(Lv33;[JLst5;)V'
    s = replace_one(read(icc), sig, sig + """
    .locals 1

    const/4 v0, 0x1
    invoke-virtual {p0, p1, p2, p3, v0}, Licc;->maxyouDelete(Lv33;[JLst5;Z)V
    return-void
.end method

.method public final maxyouDelete(Lv33;[JLst5;Z)V""")
    # v8 is scratch here, next assigned immediately before the stock DB write.
    old = """    check-cast v4, Lk5b;

    iget-wide v12, v4, Lxt0;->a:J"""
    s = replace_one(s, old, """    check-cast v4, Lk5b;

    move/from16 v8, p4
    if-nez v8, :maxyou_skip
    invoke-static {v1, v4}, Licc;->maxyouCopy(Lv33;Lk5b;)V
    :maxyou_skip
    iget-wide v12, v4, Lxt0;->a:J""")
    # Map only plain text, live or edited, with a matching local chat id.
    pending[icc] = s + """
.method private static maxyouCopy(Lv33;Lk5b;)V
    .locals 11

    iget-object v0, p1, Lk5b;->j:Lj9b;
    sget-object v1, Lj9b;->b:Lj9b;
    if-eq v0, v1, :maxyou_live
    sget-object v1, Lj9b;->d:Lj9b;
    if-ne v0, v1, :maxyou_done
    :maxyou_live
    invoke-virtual {p1}, Lk5b;->C()Z
    move-result v0
    if-nez v0, :maxyou_done
    iget-object v0, p1, Lk5b;->G:Ltt5;
    if-nez v0, :maxyou_done
    iget-wide v0, p0, Lv33;->a:J
    iget-wide v2, p1, Lk5b;->h:J
    cmp-long v4, v0, v2
    if-nez v4, :maxyou_done
    iget-wide v0, p0, Lv33;->f:J
    invoke-virtual {p0}, Lv33;->A()J
    move-result-wide v2
    iget-wide v4, p1, Lk5b;->b:J
    iget-wide v6, p1, Lk5b;->e:J
    iget-wide v8, p1, Lk5b;->c:J
    iget-object v10, p1, Lk5b;->g:Ljava/lang/String;
    invoke-static/range {v0 .. v10}, """ + J + """;->save(JJJJJLjava/lang/String;)V
    :maxyou_done
    return-void
.end method
"""

    # Restore the original screen for incremental builds that used the old badge.
    screen = 'smali_classes2/one/me/chatscreen/ChatScreen.smali'
    pending[screen] = read(screen)

    # classes2 is at its method limit. Relocate just this adapter to classes3
    # in staging. Stock pj6 indexes only MessageModel instances and records
    # actual positions, including any intervening non-message rows.
    adapter = 'smali_classes2/kfb.smali'
    s = replace_one(read(adapter), '.implements Llfb;', """.implements Llfb;
.implements @J$Adapter;

.field private final maxyouFeed:@J$Feed;""".replace('@J', J))
    anchor = '    iput-object p1, p0, Lkfb;->A:Ljava/util/ArrayList;'
    s = replace_one(s, anchor, anchor + """
    new-instance p1, @J$Feed;
    invoke-direct {p1, p0}, @J$Feed;-><init>(@J$Adapter;)V
    iput-object p1, p0, Lkfb;->maxyouFeed:@J$Feed;""")
    sig = '.method public final J(Ljava/util/List;Ljava/lang/Runnable;)V'
    s = replace_one(s, sig, sig + """
    .locals 1

    iget-object v0, p0, Lkfb;->maxyouFeed:@J$Feed;
    invoke-virtual {v0, p1, p2}, @J$Feed;->submit(Ljava/util/List;Ljava/lang/Runnable;)V
    return-void
.end method

.method public final maxyouSubmit(Ljava/util/List;Ljava/lang/Runnable;)V""")
    anchor = '    check-cast p2, Lmu9;'
    s = replace_one(s, anchor, anchor + """

    instance-of v0, p1, LMaxYouHolder;
    if-eqz v0, :maxyou_stock_bind
    invoke-virtual {p1, p2}, Lcjh;->B(Lmu9;)V
    return-void
    :maxyou_stock_bind""")
    anchor = '.method public final x(Landroid/view/ViewGroup;I)Lkmf;\n    .locals 11'
    s = replace_one(s, anchor, anchor + """

    const v0, 0x4d590001
    if-ne p2, v0, :maxyou_stock_create
    invoke-static {p1}, @J;->create(Landroid/view/ViewGroup;)Landroid/view/View;
    move-result-object p1
    new-instance p0, LMaxYouHolder;
    invoke-direct {p0, p1}, Lkmf;-><init>(Landroid/view/View;)V
    return-object p0
    :maxyou_stock_create""")
    s += """
.method public final maxyouScope()[J
    .locals 5

    iget-object v0, p0, Lkfb;->x:Lvib;
    iget-object v0, v0, Lvib;->b:Lone/me/messages/list/ui/MessagesListWidget;
    invoke-virtual {v0}, Lcom/bluelinelabs/conductor/Controller;->getArgs()Landroid/os/Bundle;
    move-result-object v1
    const-string v2, "ARG_COMMENTS_ID"
    invoke-virtual {v1, v2}, Landroid/os/BaseBundle;->containsKey(Ljava/lang/String;)Z
    move-result v2
    if-nez v2, :maxyou_empty
    const-string v2, "ARG_IS_PREVIEW"
    invoke-virtual {v1, v2}, Landroid/os/BaseBundle;->getBoolean(Ljava/lang/String;)Z
    move-result v2
    if-nez v2, :maxyou_empty
    invoke-virtual {v0}, Lone/me/messages/list/ui/MessagesListWidget;->E1()Lsib;
    move-result-object v0
    iget-object v0, v0, Lsib;->b2:Lcff;
    iget-object v0, v0, Lcff;->a:Lnwh;
    invoke-interface {v0}, Lnwh;->getValue()Ljava/lang/Object;
    move-result-object v0
    check-cast v0, Lv33;
    if-eqz v0, :maxyou_empty
    const/4 v1, 0x2
    new-array v1, v1, [J
    const/4 v2, 0x0
    iget-wide v3, v0, Lv33;->f:J
    aput-wide v3, v1, v2
    const/4 v2, 0x1
    invoke-virtual {v0}, Lv33;->A()J
    move-result-wide v3
    aput-wide v3, v1, v2
    return-object v1
    :maxyou_empty
    const/4 v0, 0x0
    return-object v0
.end method

.method public final maxyouRow(@J$Copy;)@J$Row;
    .locals 1

    new-instance v0, LMaxYouRow;
    invoke-direct {v0, p0, p1}, LMaxYouRow;-><init>(@J$Adapter;@J$Copy;)V
    return-object v0
.end method
"""
    for name, field in [('Id', 'b'), ('Time', 'c')]:
        s += f"""
.method public final maxyou{name}(Ljava/lang/Object;)J
    .locals 2

    instance-of v0, p1, {MODEL}
    if-eqz v0, :maxyou_other
    check-cast p1, {MODEL}
    iget-wide v0, p1, {MODEL}->{field}:J
    return-wide v0
    :maxyou_other
    const-wide/16 v0, 0x0
    return-wide v0
.end method
"""
    pending['smali_classes3/kfb.smali'] = s.replace('@J', J)
    pending['smali_classes3/MaxYouRow.smali'] = """.class public final LMaxYouRow;
.super @J$Row;
.implements Lmu9;

.method public constructor <init>(@J$Adapter;@J$Copy;)V
    .locals 0
    invoke-direct {p0, p1, p2}, @J$Row;-><init>(@J$Adapter;@J$Copy;)V
    return-void
.end method

.method public final j()I
    .locals 1
    const v0, 0x4d590001
    return v0
.end method
""".replace('@J', J)
    pending['smali_classes3/MaxYouHolder.smali'] = """.class public final LMaxYouHolder;
.super Lcjh;

.method public final B(Lmu9;)V
    .locals 0
    iget-object p0, p0, Lkmf;->a:Landroid/view/View;
    check-cast p1, @J$Row;
    invoke-static {p0, p1}, @J;->bind(Landroid/view/View;@J$Row;)V
    return-void
.end method

.method public final F()V
    .locals 1
    iget-object p0, p0, Lkmf;->a:Landroid/view/View;
    const/4 v0, 0x0
    invoke-static {p0, v0}, @J;->bind(Landroid/view/View;@J$Row;)V
    return-void
.end method
""".replace('@J', J)
    for file, text in pending.items():
        dest = (work / file).resolve()
        if work not in dest.parents:
            raise ValueError('Unexpected output path')
        if not dest.exists() or dest.read_text(encoding='utf-8') != text:
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_text(text, encoding='utf-8', newline='\n')

    original = (work / adapter).resolve()
    if work not in original.parents:
        raise ValueError("Unexpected adapter path")
    if original.is_file():
        if original.read_text(encoding="utf-8") != read(adapter):
            raise ValueError("Unexpected staging adapter")
        original.unlink()
