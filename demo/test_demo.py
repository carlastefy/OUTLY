import importlib.util
import os
from pathlib import Path
import tempfile
import unittest

SPEC = importlib.util.spec_from_file_location('demo', Path(__file__).with_name('demo.py'))
assert SPEC is not None and SPEC.loader is not None

class DemoLauncherTest(unittest.TestCase):
    def test_local_configuration_is_persistent_and_private(self):
        assert SPEC is not None and SPEC.loader is not None
        module = importlib.util.module_from_spec(SPEC)
        SPEC.loader.exec_module(module)
        with tempfile.TemporaryDirectory() as directory:
            state = Path(directory)
            module.create_config(state)
            before = (state / 'backend.properties').read_bytes()
            module.create_config(state)
            self.assertEqual(before, (state / 'backend.properties').read_bytes())
            self.assertIn(b'jdbc:mysql://127.0.0.1:3307/outly_demo', before)
            self.assertIn(b'server.address=127.0.0.1', before)
            self.assertNotIn(b'enzonic', before)
            if os.name != 'nt':
                self.assertEqual(0o600, (state / 'backend.properties').stat().st_mode & 0o777)

    def test_backend_ownership_accepts_encoded_paths_and_rejects_other_processes(self):
        assert SPEC is not None and SPEC.loader is not None
        module = importlib.util.module_from_spec(SPEC)
        SPEC.loader.exec_module(module)
        from unittest.mock import patch
        fixture = Path(tempfile.gettempdir()).resolve() / 'Outly Demo'
        jar = fixture / 'backend.jar'
        state = fixture / '.local-demo'
        with patch.object(module, 'JAR', jar), patch.object(module, 'STATE', state):
            self.assertTrue(module.backend_owned(f'java -jar {jar} --spring.config.additional-location={(state / "backend.properties").as_uri()}'))
            self.assertFalse(module.backend_owned('java -jar unrelated-backend.jar'))

    def test_database_uses_backend_schema_resource(self):
        import zipfile
        from unittest.mock import patch
        assert SPEC is not None and SPEC.loader is not None
        module = importlib.util.module_from_spec(SPEC)
        SPEC.loader.exec_module(module)
        expected = module.ROOT / 'backend/src/main/resources/db/schema.sql'
        with tempfile.TemporaryDirectory() as directory:
            state = Path(directory)
            jar = state / 'backend.jar'
            with zipfile.ZipFile(jar, 'w') as archive:
                archive.writestr('BOOT-INF/lib/mysql-connector-j-test.jar', b'')
            with patch.object(module, 'JAR', jar), patch.object(module, 'STATE', state), \
                    patch.object(module, 'java', return_value='java'), \
                    patch.object(module.subprocess, 'run') as run:
                module.database('init')
                self.assertEqual(str(expected), run.call_args.args[0][-1])
                self.assertTrue(expected.is_file())
                self.assertFalse((module.ROOT / 'demo/schema.sql').exists())

    def test_backend_and_launcher_disable_automatic_sql_initialization(self):
        root = Path(__file__).resolve().parents[1]
        properties = (root / 'backend/src/main/resources/application.properties').read_text()
        self.assertIn('spring.sql.init.mode=never', properties.splitlines())
        assert SPEC is not None and SPEC.loader is not None
        module = importlib.util.module_from_spec(SPEC)
        SPEC.loader.exec_module(module)
        with tempfile.TemporaryDirectory() as directory:
            state = Path(directory)
            module.create_config(state)
            self.assertIn('spring.sql.init.mode=never',
                          (state / 'backend.properties').read_text().splitlines())

    def test_schema_has_structure_only(self):
        import re
        sql = (Path(__file__).resolve().parents[1]
               / 'backend/src/main/resources/db/schema.sql').read_text()
        self.assertEqual(12, len(re.findall(r'CREATE TABLE', sql)))
        self.assertNotRegex(sql, r'(?im)^\s*(INSERT|REPLACE|LOAD|DROP)\b')
        self.assertNotRegex(sql, r'AUTO_INCREMENT=\d+')

if __name__ == '__main__':
    unittest.main()
