#!/usr/bin/env python3
"""Native, loopback-only demo. Requires Python 3, JDK 17 and a built backend JAR."""
import argparse
import os
from pathlib import Path
import secrets
import shutil
import socket
import subprocess
import time
import urllib.error
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
STATE = ROOT / '.local-demo'
JAR = ROOT / 'backend/target/backend-0.0.1-SNAPSHOT.jar'
URL = 'jdbc:mysql://127.0.0.1:3307/outly_demo?sslMode=DISABLED&allowPublicKeyRetrieval=true&connectTimeout=5000&socketTimeout=10000'


def create_config(state):
    state.mkdir(mode=0o700, parents=True, exist_ok=True)
    for name, text in {
        'backend.properties': 'server.address=127.0.0.1\nserver.port=8080\nspring.datasource.url=' + URL
        + '\nspring.datasource.username=outly_demo\nspring.datasource.password=' + secrets.token_hex(24)
        + '\nspring.sql.init.mode=never\n',
        'admin.properties': 'password=' + secrets.token_hex(24) + '\n',
    }.items():
        path = state / name
        if not path.exists():
            descriptor = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(descriptor, 'w', encoding='ascii') as stream:
                stream.write(text)


def java():
    home = os.environ.get('JAVA_HOME')
    binary = str(Path(home) / 'bin' / ('java.exe' if os.name == 'nt' else 'java')) if home else shutil.which('java')
    if not binary:
        raise RuntimeError('Install JDK 17; JAVA_HOME must point to its root, not bin.')
    version = subprocess.run([binary, '-version'], capture_output=True, text=True, check=True)
    if 'version "17.' not in version.stderr:
        raise RuntimeError('JDK 17 required. Set JAVA_HOME to the JDK 17 root.')
    return binary


def mysqld():
    home = os.environ.get('MYSQL_HOME')
    candidates = [Path(home) / p for p in ('bin/mysqld.exe', 'bin/mysqld', 'libexec/mysqld')] if home else []
    found = next((str(p) for p in candidates if p.is_file()), shutil.which('mysqld'))
    if not found:
        raise RuntimeError('Install native MySQL 8.4 (not MariaDB); set MYSQL_HOME to its installation root.')
    version = subprocess.run([found, '--no-defaults', '--version'], capture_output=True, text=True, check=True)
    if 'Ver 8.' not in version.stdout or 'MariaDB' in version.stdout:
        raise RuntimeError('Native MySQL 8.x is required (8.4 tested).')
    return Path(found).resolve()


def listening(port):
    try:
        with socket.create_connection(('127.0.0.1', port), timeout=1):
            return True
    except OSError:
        return False


def launch(command, logfile):
    with open(logfile, 'ab') as log:
        if os.name == 'nt':
            return subprocess.Popen(command, cwd=ROOT, stdin=subprocess.DEVNULL, stdout=log, stderr=log,
                                    creationflags=subprocess.CREATE_NEW_PROCESS_GROUP)
        return subprocess.Popen(command, cwd=ROOT, stdin=subprocess.DEVNULL, stdout=log, stderr=log,
                                start_new_session=True)


def start_mysql(initialize=False):
    binary = mysqld()
    data = STATE / 'mysql'
    args = [str(binary), '--no-defaults', '--basedir=' + str(binary.parent.parent), '--datadir=' + str(data),
            '--secure-file-priv=NULL']
    if not (data / 'mysql').exists():
        if not initialize:
            raise RuntimeError('Run init first. Existing data are never reset.')
        data.mkdir(exist_ok=True)
        subprocess.run(args + ['--initialize-insecure', '--log-error=' + str(STATE / 'mysql-init.log')], check=True)
    if listening(3307):
        if not (STATE / 'mysql.pid').exists():
            raise RuntimeError('Port 3307 already in use by an unowned server; refusing.')
        return
    process = launch(args + ['--bind-address=127.0.0.1', '--port=3307', '--mysqlx=OFF',
                            '--socket=' + str(STATE / 'mysql.sock'), '--pid-file=' + str(STATE / 'mysql.pid'),
                            '--log-error=' + str(STATE / 'mysql.log')], STATE / 'mysql-console.log')
    for _ in range(60):
        if listening(3307):
            return
        if process.poll() is not None:
            break
        time.sleep(1)
    raise RuntimeError('MySQL startup failed; inspect .local-demo/mysql.log.')


def database(action):
    if not JAR.is_file():
        raise RuntimeError('Build backend first: cd backend && ./mvnw -B verify')
    with zipfile.ZipFile(JAR) as archive:
        driver = next(n for n in archive.namelist() if n.startswith('BOOT-INF/lib/mysql-connector-j-') and n.endswith('.jar'))
        (STATE / 'connector.jar').write_bytes(archive.read(driver))
        # Use the exact built application classes, including its real PasswordService.
        for entry in archive.namelist():
            if entry.startswith('BOOT-INF/classes/') and entry.endswith('.class'):
                target = STATE / 'classes' / entry.removeprefix('BOOT-INF/classes/')
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(archive.read(entry))
    classpath = os.pathsep.join(str(STATE / p) for p in ('connector.jar', 'classes'))
    subprocess.run([java(), '--class-path', classpath, str(ROOT / 'demo/Database.java'), action, str(STATE),
                    str(ROOT / 'backend/src/main/resources/db/schema.sql')], check=True)


def start():
    if not (STATE / 'initialized').exists():
        raise RuntimeError('Run init first.')
    start_mysql()
    if listening(8080):
        if not (STATE / 'backend.pid').exists():
            raise RuntimeError('Port 8080 already in use; refusing to claim another backend.')
        print('Backend already listening on 127.0.0.1:8080.')
        return
    process = launch([java(), '-jar', str(JAR), '--spring.config.additional-location=' + (STATE / 'backend.properties').as_uri()],
                     STATE / 'backend.log')
    (STATE / 'backend.pid').write_text(str(process.pid))
    for _ in range(60):
        try:
            urllib.request.urlopen('http://127.0.0.1:8080/api/utenti/me', timeout=1)
        except urllib.error.HTTPError as error:
            if error.code == 401:
                print('Backend ready at 127.0.0.1:8080 (unauthenticated 401; run smoke for DB proof).')
                return
        except OSError:
            pass
        if process.poll() is not None:
            break
        time.sleep(1)
    raise RuntimeError('Backend startup failed; inspect .local-demo/backend.log.')


def backend_owned(command):
    return str(JAR) in command and (STATE / 'backend.properties').as_uri() in command


def stop():
    # Database shutdown uses JDBC authentication, not an arbitrary PID from a file.
    if listening(8080) and (STATE / 'backend.pid').exists():
        pid = int((STATE / 'backend.pid').read_text())
        if os.name == 'nt':
            inspection = subprocess.run(['powershell', '-NoProfile', '-NonInteractive', '-Command',
                f'(Get-CimInstance Win32_Process -Filter "ProcessId = {pid}").CommandLine'],
                capture_output=True, text=True, check=True)
            if not backend_owned(inspection.stdout):
                raise RuntimeError('Backend PID ownership mismatch; refusing to stop.')
            subprocess.run(['taskkill', '/PID', str(pid), '/T'], check=True)
        else:
            # Refuse stale/reused PID files instead of killing unrelated user work.
            cmdline = Path(f'/proc/{pid}/cmdline').read_bytes().decode().replace('\0', ' ')
            if not backend_owned(cmdline):
                raise RuntimeError('Backend PID ownership mismatch; refusing to stop.')
            import signal
            os.kill(pid, signal.SIGTERM)
        (STATE / 'backend.pid').unlink()
    if listening(3307):
        database('shutdown')
    print('Stop requested; persistent data retained. Emulator is not stopped.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('action', choices=['init', 'start', 'seed', 'stop', 'status', 'reverse'])
    parser.add_argument('--serial', help='Explicit emulator serial (never uses an attached phone by default)')
    parser.add_argument('--upgrade-fixtures', action='store_true',
                        help='With seed only: explicitly upgrade the exact legacy synthetic fixture after backing up locally')
    args = parser.parse_args()
    if args.upgrade_fixtures and args.action != 'seed':
        parser.error('--upgrade-fixtures is allowed only with seed')
    if args.action == 'status':
        print({'mysql_3307': listening(3307), 'backend_8080': listening(8080)})
    elif args.action == 'reverse':
        if not args.serial or not args.serial.startswith('emulator-'):
            parser.error('reverse requires --serial emulator-NNNN')
        subprocess.run(['adb', '-s', args.serial, 'reverse', 'tcp:8080', 'tcp:8080'], check=True)
        print('Reverse ready. Build Android with -PoutlyBaseUrl=http://127.0.0.1:8080/')
    elif args.action == 'stop':
        stop()
    else:
        java()
        create_config(STATE)
        if args.action == 'init':
            start_mysql(initialize=True)
            database('init')
            (STATE / 'initialized').touch()
            print('Local schema initialized. No demo rows added; run seed explicitly.')
        elif args.action == 'seed':
            if not (STATE / 'initialized').exists():
                raise RuntimeError('Run init first.')
            start_mysql()
            database('seed-upgrade' if args.upgrade_fixtures else 'seed')
        else:
            start()

if __name__ == '__main__':
    try:
        main()
    except (RuntimeError, subprocess.CalledProcessError) as error:
        # CalledProcessError contains commands, never credential values.
        raise SystemExit(str(error)) from None
