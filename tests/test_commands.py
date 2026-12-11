import unittest

from commands import parse_alarm_time, parse_command, remove_wake_word


class CommandParsingTests(unittest.TestCase):
    def test_wake_word(self):
        self.assertEqual(remove_wake_word("Aýna, sagat näçe?"), "sagat näçe?")
        self.assertEqual(parse_command("Aýna jaň et Annagül"), ("call", "Annagül"))

    def test_alarm_time_validation(self):
        self.assertEqual(parse_alarm_time("budilnik 7:30"), (7, 30))
        self.assertEqual(parse_alarm_time("budilnik 7"), (7, 0))
        self.assertIsNone(parse_alarm_time("budilnik 24:00"))
        self.assertIsNone(parse_alarm_time("budilnik wagty"))

    def test_multik_navigation(self):
        self.assertEqual(parse_command("Öňe geçir"), ("media_next", ""))
        self.assertEqual(parse_command("Yza geçir"), ("media_previous", ""))
        self.assertEqual(
            parse_command("Aýna, multik çat"),
            ("app", ("com.miui.videoplayer", "Mi Video")),
        )

    def test_phone_commands(self):
        self.assertEqual(parse_command("Jaň et Annagül"), ("call", "Annagül"))
        self.assertEqual(
            parse_command("SMS 12345678: Salam"),
            ("sms", ("12345678", "Salam")),
        )

    def test_offline_device_commands(self):
        self.assertEqual(parse_command("Batareýa"), ("battery", ""))
        self.assertEqual(parse_command("Internet"), ("network", ""))
        self.assertEqual(
            parse_command("Ýagtylygy peselt"), ("brightness", "down")
        )


if __name__ == "__main__":
    unittest.main()
