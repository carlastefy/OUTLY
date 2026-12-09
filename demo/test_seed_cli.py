import importlib.util
from pathlib import Path
import unittest
from unittest.mock import patch


class SeedCliTest(unittest.TestCase):
    def test_fixture_upgrade_requires_explicit_seed_option(self):
        spec = importlib.util.spec_from_file_location('demo', Path(__file__).with_name('demo.py'))
        assert spec is not None and spec.loader is not None
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        with patch.object(module, 'java'), patch.object(module, 'create_config'), \
                patch.object(module, 'start_mysql'), patch.object(module, 'database') as database, \
                patch.object(module.Path, 'exists', return_value=True):
            with patch('sys.argv', ['demo.py', 'seed']):
                module.main()
                database.assert_called_once_with('seed')
            database.reset_mock()
            with patch('sys.argv', ['demo.py', 'seed', '--upgrade-fixtures']):
                module.main()
                database.assert_called_once_with('seed-upgrade')


if __name__ == '__main__':
    unittest.main()
