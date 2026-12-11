import re,subprocess,time,xml.etree.ElementTree as ET
PKG='com.arielmoon.kitsune'
FIX='com.arielmoon.kitsunefixture'
def adb(*args):return subprocess.check_output(['adb',*args],text=True,stderr=subprocess.STDOUT).strip()
def find(text,partial=False,timeout=70):
    end=time.monotonic()+timeout
    while time.monotonic()<end:
        try:
            adb('shell','uiautomator','dump','/sdcard/kitsune-test.xml')
            root=ET.fromstring(adb('shell','cat','/sdcard/kitsune-test.xml'))
            for n in root.iter('node'):
                t=n.get('text','').casefold()
                if text.casefold() in t if partial else t==text.casefold():return n
        except (subprocess.CalledProcessError,ET.ParseError):pass
        time.sleep(1)
    try:
        print('Last UI:', ET.tostring(root, encoding='unicode'))
        print('Accessibility:', adb('shell','dumpsys','accessibility'))
        print('Activity:', adb('shell','dumpsys','activity','activities')[-12000:])
        print('Errors:', adb('logcat','-d','-s','AndroidRuntime:E')[-12000:])
    except Exception: pass
    raise AssertionError('Not found: '+text)
def tap(text,partial=False):
    n=find(text,partial);a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds','')))
    adb('shell','input','tap',str((a+c)//2),str((b+d)//2))
def main():
    adb('install','-r','KITSUNE-5.0.0.apk')
    adb('install','-r','fixture/build/outputs/apk/debug/fixture-debug.apk')
    adb('shell','wm','size','1080x2160')
    adb('shell','wm','density','320')
    adb('shell','input','keyevent','82')
    adb('shell','am','start','-W','-n',FIX+'/.Fixture')
    find('Fixture ready')
    assert adb('shell','run-as',FIX,'cat','files/keep.txt')=='PRESERVE'
    assert 'temporary.bin' in adb('shell','run-as',FIX,'ls','cache')
    adb('shell','appops','set',PKG,'GET_USAGE_STATS','allow')
    adb('shell','settings','put','secure','enabled_accessibility_services',PKG+'/'+PKG+'.CacheService')
    adb('shell','settings','put','secure','accessibility_enabled','1')
    for attempt in range(30):
        state=adb('shell','dumpsys','accessibility')
        if any('CacheService' in line and ('bound' in line.lower() or 'AccessibilityService' in line) for line in state.splitlines()): break
        time.sleep(1)
    print('Accessibility state:', state)
    time.sleep(5)
    adb('shell','am','start','-W','-n',PKG+'/.MainActivity')
    tap('Analizar celular')
    find('Limpieza rápida')
    tap('Ver qué se limpiará')
    find('KITSUNE QA Fixture',True)
    tap('Confirmar selección')
    tap('Limpiar ahora')
    tap('Empezar limpieza')
    find('Resultado de limpieza',False,100)
    find('1 verificadas',True)
    assert 'temporary.bin' not in adb('shell','run-as',FIX,'ls','cache')
    assert adb('shell','run-as',FIX,'cat','files/keep.txt')=='PRESERVE'
    assert 'TEST_ONLY' in adb('shell','run-as',FIX,'cat','shared_prefs/account.xml')
    print('PASS: actual third-party cache removed; private file and preferences preserved')
if __name__=='__main__':main()
