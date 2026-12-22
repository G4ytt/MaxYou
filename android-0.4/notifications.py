"""Use the stock chat notification content setting without changing the account."""
from pathlib import Path


FLAG = '"app.notification.show.text"'
HOOK = 'Ldev/g4ytt/maxyou/preview/Privacy;->showMessageContent(Z)Z'


def apply(base: Path, work: Path):
    base, work = base.resolve(), work.resolve()
    if base == work or base in work.parents or work in base.parents:
        raise ValueError('Separate staging directory required')
    pending = {}
    # ChatNotification construction for messages, comments and bundled pushes,
    # plus the matching chat actions. Leave account preferences and all other
    # Android notifications (calls, services, authentication) alone.
    for name, count in (('cy9', 2), ('t47', 1), ('jyc', 1)):
        file = Path('smali') / (name + '.smali')
        target = (work / file).resolve()
        if work not in target.parents:
            raise ValueError('Unexpected notification output path')
        src = (base / file).read_text(encoding='utf-8')
        if src.count(FLAG) != count or 'Lxh3;' not in src or HOOK in src:
            raise ValueError('Unexpected chat notification builder: ' + name)
        parts = src.split(FLAG)
        for i in range(1, count + 1):
            before, separator, after = parts[i].partition(
                'Lul9;->getBoolean(Ljava/lang/String;Z)Z\n\n    move-result ')
            if not separator or len(before) > 180:
                raise ValueError('Unexpected notification preference lookup: ' + name)
            register, newline, rest = after.partition('\n')
            if register not in ('v6', 'p1', 'v8', 'p3'):
                raise ValueError('Unexpected notification register: ' + register)
            parts[i] = (before + separator + register + '\n\n'
                        f'    invoke-static/range {{{register} .. {register}}}, {HOOK}\n\n'
                        f'    move-result {register}' + newline + rest)
        pending[target] = FLAG.join(parts)
    for target, content in pending.items():
        if not target.is_file() or target.read_text(encoding='utf-8') != content:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(content, encoding='utf-8', newline='\n')
