import re, subprocess, time, xml.etree.ElementTree as ET
PKG = 'com.arielmoon.kitsune'
def adb(*args):
    return subprocess.check_output(['adb', *args], text=True, stderr=subprocess.STDOUT).strip()
def snapshot():
    adb('shell','uiautomator','dump','/sdcard/kitsune-smoke.xml')
    return ET.fromstring(adb('shell','cat','/sdcard/kitsune-smoke.xml'))
def find(text, contains=False, timeout=45):
    end=time.monotonic()+timeout
    while time.monotonic()<end:
        try:
            for n in snapshot().iter('node'):
                t=n.get('text','').casefold(); expected=text.casefold()
                if (expected in t if contains else t==expected):
                    return n
        except (subprocess.CalledProcessError,ET.ParseError):
            pass
        time.sleep(1)
    raise AssertionError('No se encontró: '+text)
def tap(text,contains=False):
    n=find(text,contains)
    a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds','')))
    adb('shell','input','tap',str((a+c)//2),str((b+d)//2))
def main():
    adb('install','-r','KITSUNE-4.0.0.apk')
    adb('shell','wm','size','1080x2160')
    adb('shell','wm','density','320')
    adb('shell','input','keyevent','82')
    adb('shell','appops','set','--uid',PKG,'MANAGE_EXTERNAL_STORAGE','allow')
    adb('shell','mkdir','-p','/sdcard/Download')
    adb('shell','sh','-c','"echo fixture > /sdcard/Download/KITSUNE_smoke.tmp; touch -t 202001010000 /sdcard/Download/KITSUNE_smoke.tmp; echo conservar > /sdcard/Download/KITSUNE_protegido.txt; echo respaldo > /sdcard/Download/KITSUNE_respaldo.apk"')
    adb('shell','am','start','-W','-n',PKG+'/.MainActivity')
    find('Tu celular, en orden')
    tap('Limpieza rápida')
    find('Limpiar recomendados',False,90)
    tap('Limpiar recomendados')
    find('¿Eliminar 1 archivos?')
    tap('Eliminar')
    find('Limpieza terminada',False,30)
    adb('shell','sh','-c','"test ! -e /sdcard/Download/KITSUNE_smoke.tmp && test -e /sdcard/Download/KITSUNE_protegido.txt && test -e /sdcard/Download/KITSUNE_respaldo.apk"')
    tap('Aceptar')
    tap('Apps')
    find('Analizador de aplicaciones')
    find('Autorizar análisis')
    adb('shell','appops','set',PKG,'GET_USAGE_STATS','allow')
    adb('shell','am','force-stop',PKG)
    adb('shell','am','start','-W','-n',PKG+'/.MainActivity')
    tap('Apps')
    tap('Analizar aplicaciones')
    find('Actualizar análisis',False,90)
    print('PASS: instalación, apertura, escaneo, selección y eliminación de archivo de prueba, conservación de otro archivo y navegación.')
if __name__=='__main__':
    main()
