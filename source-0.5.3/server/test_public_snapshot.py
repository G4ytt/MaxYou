"""Offline smoke tests for the privacy-preserving public source snapshot."""
import os
import unittest
from unittest.mock import patch
import registry


class PublicSnapshot(unittest.TestCase):
    def test_pins_are_configured_at_import(self):
        self.assertEqual(registry.OWNER_KEY, os.getenv("MAXYOU_OWNER_PIN_SHA256"))
        self.assertEqual(registry.SECOND_KEY, os.getenv("MAXYOU_SECOND_PIN_SHA256"))

    def test_missing_pins_do_not_allow_any_accounts(self):
        with patch.object(registry, "OWNER_KEY", None), patch.object(registry, "SECOND_KEY", None):
            with self.assertRaises(ValueError):
                registry.pinned_ids("1", "2")

    def test_fresh_in_memory_registry_has_configured_roles(self):
        with (patch.object(registry, "OWNER_KEY", registry.lookup_key(1)),
              patch.object(registry, "SECOND_KEY", registry.lookup_key(2))):
            store = registry.Registry(":memory:", "1", "2")
            try:
                for number in (1, 2):
                    self.assertEqual(store.lookup({"key": registry.lookup_key(number)})["role"], "developer")
                self.assertEqual(store.lookup({"key": registry.lookup_key(3)})["role"], "none")
            finally:
                store.db.close()


if __name__ == "__main__":
    unittest.main()
