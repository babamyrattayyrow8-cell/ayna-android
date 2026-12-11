"""Aýna: a lightweight, offline-first Turkmen Android assistant."""

import re
from datetime import datetime

from kivy.app import App
from kivy.clock import Clock
from kivy.metrics import dp
from kivy.graphics import Color, Ellipse, Rectangle, RoundedRectangle
from kivy.uix.anchorlayout import AnchorLayout
from kivy.uix.boxlayout import BoxLayout
from kivy.uix.button import Button
from kivy.uix.label import Label
from kivy.uix.scrollview import ScrollView
from kivy.uix.textinput import TextInput

from commands import parse_command


class ColorPanel(BoxLayout):
    def __init__(self, panel_color, radius=22, **kwargs):
        super().__init__(**kwargs)
        self._panel_color = panel_color
        self._radius = dp(radius)
        with self.canvas.before:
            Color(*self._panel_color)
            self._panel = RoundedRectangle(
                pos=self.pos, size=self.size, radius=[self._radius]
            )
        self.bind(pos=self._sync_panel, size=self._sync_panel)

    def _sync_panel(self, *_):
        self._panel.pos = self.pos
        self._panel.size = self.size


class SoftButton(Button):
    def __init__(self, fill, text_color=(1, 1, 1, 1), radius=16, **kwargs):
        super().__init__(**kwargs)
        self.background_normal = ""
        self.background_down = ""
        self.background_color = (0, 0, 0, 0)
        self.color = text_color
        self.bold = True
        self._fill = fill
        with self.canvas.before:
            self._fill_instruction = Color(*self._fill)
            self._button_shape = RoundedRectangle(
                pos=self.pos, size=self.size, radius=[dp(radius)]
            )
        self.bind(pos=self._sync_shape, size=self._sync_shape)
        self.bind(state=self._update_fill)

    def _sync_shape(self, *_):
        self._button_shape.pos = self.pos
        self._button_shape.size = self.size

    def _update_fill(self, *_):
        self._fill_instruction.rgba = (
            tuple(channel * 0.82 for channel in self._fill[:3]) + (1,)
            if self.state == "down"
            else self._fill
        )


class MessageBubble(BoxLayout):
    def __init__(self, message, user, **kwargs):
        super().__init__(
            orientation="vertical",
            size_hint=(0.9, None),
            padding=(dp(15), dp(10)),
            spacing=dp(3),
            **kwargs
        )
        self.user = user
        fill = (0.30, 0.22, 0.48, 1) if user else (0.14, 0.12, 0.21, 1)
        with self.canvas.before:
            Color(*fill)
            self._shape = RoundedRectangle(
                pos=self.pos, size=self.size, radius=[dp(18)]
            )
        self.bind(pos=self._sync_shape, size=self._sync_shape)

        author = Label(
            text="SIZ" if user else "AÝNA",
            color=(0.82, 0.72, 1, 1) if user else (0.65, 0.91, 0.84, 1),
            font_size="10sp",
            bold=True,
            halign="left",
            valign="middle",
            size_hint_y=None,
            height=dp(16),
        )
        self.add_widget(author)
        body = Label(
            text=message,
            color=(0.97, 0.96, 1, 1),
            font_size="15sp",
            halign="left",
            valign="top",
            size_hint_y=None,
        )
        body.bind(
            width=lambda widget, width: setattr(widget, "text_size", (width, None)),
            texture_size=lambda widget, size: setattr(
                widget, "height", max(dp(20), size[1])
            ),
        )
        self.add_widget(body)
        self.bind(minimum_height=self.setter("height"))

    def _sync_shape(self, *_):
        self._shape.pos = self.pos
        self._shape.size = self.size


class AndroidPhone:
    """Small Android bridge. Everything else remains usable without networking."""

    def __init__(self, app):
        self.app = app
        self.activity = None
        self.Intent = None
        self.Uri = None
        self._recognizer = None
        self._listener = None
        self._tts = None
        self._phone_class = None
        self._listening = False
        try:
            from android import mActivity
            from jnius import autoclass
            from plyer import tts

            self.activity = mActivity
            self.Intent = autoclass("android.content.Intent")
            self.Uri = autoclass("android.net.Uri")
            self._phone_class = autoclass
            self._tts = tts
            self.app.set_voice_status(
                "Telefonuň esasy tekst-ses hyzmaty ulanylýar. RHVoice üçin ony Android sazlamalarynda saýlaň."
            )
            self._request_permissions()
        except ImportError:
            self.app.set_voice_status("Android funksiýalary diňe telefonda elýeterlidir.")

    def _request_permissions(self):
        try:
            from android.permissions import Permission, request_permissions

            request_permissions([Permission.RECORD_AUDIO, Permission.READ_CONTACTS])
        except (ImportError, AttributeError):
            pass

    def speak(self, text):
        if self._tts:
            try:
                self._tts.speak(text)
            except Exception:
                self.app.set_voice_status("Sesli jogap üçin RHVoice-ni Android sazlamalarynda barlaň.")

    def _start_activity(self, intent):
        try:
            self.activity.startActivity(intent)
            return True
        except Exception:
            return False

    def launch_app(self, package_name, display_name):
        try:
            intent = self.activity.getPackageManager().getLaunchIntentForPackage(package_name)
            if intent is None:
                self.app.reply("{} programmasy tapylmady.".format(display_name))
                return
            self._start_activity(intent)
        except Exception:
            self.app.reply("{} programmasyny açyp bolmady.".format(display_name))

    def dial(self, number):
        number = re.sub(r"[^\d+]", "", number)
        if not number:
            self.app.reply("Kimiň adyna ýa-da haýsy belgä jaň etmeli?")
            return
        intent = self.Intent(self.Intent.ACTION_DIAL)
        intent.setData(self.Uri.fromParts("tel", number, None))
        if self._start_activity(intent):
            self.app.reply("Belgi jaň panelinde açyldy. Jaňy özüňiz tassyklap bilersiňiz.")
        else:
            self.app.reply("Jaň panelini açyp bolmady.")

    def set_alarm(self, hour, minute):
        intent = self.Intent("android.intent.action.SET_ALARM")
        intent.putExtra("android.intent.extra.alarm.HOUR", int(hour))
        intent.putExtra("android.intent.extra.alarm.MINUTES", int(minute))
        intent.putExtra("android.intent.extra.alarm.MESSAGE", "Aýna")
        if self._start_activity(intent):
            self.app.reply("Budilnik goýmak üçin sagat programmasy açyldy.")
        else:
            self.app.reply("Budilnik goýýan programma tapylmady.")

    def compose_sms(self, number, message):
        intent = self.Intent(self.Intent.ACTION_SENDTO)
        intent.setData(self.Uri.parse("smsto:" + re.sub(r"[^\d+]", "", number)))
        intent.putExtra("sms_body", message)
        if not self._start_activity(intent):
            self.app.reply("SMS programmasyny açyp bolmady.")

    def find_contact(self, name, call=False):
        if not name:
            self.app.reply("Kontaktyň adyny ýazyň.")
            return
        try:
            from jnius import autoclass

            phone = autoclass("android.provider.ContactsContract$CommonDataKinds$Phone")
            cursor = self.activity.getContentResolver().query(
                phone.CONTENT_URI, None, None, None, None
            )
            if cursor is None:
                self.app.reply("Kontaktlary okap bolmady.")
                return
            found = None
            try:
                name_column = cursor.getColumnIndex(phone.DISPLAY_NAME)
                number_column = cursor.getColumnIndex(phone.NUMBER)
                query = name.casefold()
                while cursor.moveToNext():
                    contact_name = cursor.getString(name_column)
                    if contact_name and query in contact_name.casefold():
                        found = (contact_name, cursor.getString(number_column))
                        break
            finally:
                cursor.close()
            if found:
                self.app.reply("{} — {}".format(*found))
                if call:
                    self.dial(found[1])
            else:
                self.app.reply("{} atly kontakt tapylmady.".format(name))
        except Exception:
            self.app.reply("Kontakt gözlemek üçin kontakt rugsadyny beriň.")

    def media_key(self, key_code, message):
        try:
            KeyEvent = self._phone_class("android.view.KeyEvent")
            intent = self.Intent("android.intent.action.MEDIA_BUTTON")
            for action in (KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP):
                intent.putExtra(
                    self.Intent.EXTRA_KEY_EVENT,
                    KeyEvent(action, key_code),
                )
                self.activity.sendOrderedBroadcast(intent, None)
            self.app.reply(message)
        except Exception:
            self.app.reply("Media dolandyryşy bu programmada elýeterli däl.")

    def open_camera(self):
        try:
            intent = self.Intent("android.media.action.IMAGE_CAPTURE")
            if not self._start_activity(intent):
                self.app.reply("Kamerany açyp bolmady.")
        except Exception:
            self.app.reply("Kamerany açyp bolmady.")

    def battery_status(self):
        try:
            IntentFilter = self._phone_class("android.content.IntentFilter")
            BatteryManager = self._phone_class("android.os.BatteryManager")
            intent = self.activity.registerReceiver(
                None, IntentFilter(self.Intent.ACTION_BATTERY_CHANGED)
            )
            level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if level < 0 or scale <= 0:
                raise ValueError("battery level unavailable")
            percent = level * 100 // scale
            if percent <= 20:
                self.app.reply("Zarýadyň azalyp barýar, öçmänkä zarýada goý.")
            elif percent == 100:
                self.app.reply("Zarýad doly doldy, tokdan aýryň.")
            else:
                self.app.reply("Zarýad {}%.".format(percent))
        except Exception:
            self.app.reply("Batareýa ýagdaýyny okap bolmady.")

    def network_status(self):
        try:
            ConnectivityManager = self._phone_class(
                "android.net.ConnectivityManager"
            )
            manager = self.activity.getSystemService("connectivity")
            network = manager.getActiveNetwork()
            capabilities = manager.getNetworkCapabilities(network) if network else None
            connected = bool(
                capabilities
                and capabilities.hasCapability(
                    ConnectivityManager.NET_CAPABILITY_INTERNET
                )
            )
            self.app.reply(
                "Internet birikmesi bar." if connected
                else "Internet kesildi, häzir diňe internetsiz režimde işleýärin."
            )
        except Exception:
            self.app.reply("Internet ýagdaýyny anyklap bolmady.")

    def brightness(self, direction):
        try:
            Settings = self._phone_class("android.provider.Settings")
            if not Settings.System.canWrite(self.activity):
                intent = self.Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                intent.setData(self.Uri.parse("package:" + self.activity.getPackageName()))
                self._start_activity(intent)
                self.app.reply("Ýagtylygy üýtgetmek üçin açylan ekranda rugsat beriň.")
                return
            resolver = self.activity.getContentResolver()
            current = Settings.System.getInt(
                resolver, Settings.System.SCREEN_BRIGHTNESS, 128
            )
            target = {
                "down": max(20, current - 80),
                "up": min(255, current + 80),
            }.get(direction, 128)
            Settings.System.putInt(
                resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0
            )
            Settings.System.putInt(
                resolver, Settings.System.SCREEN_BRIGHTNESS, target
            )
            self.app.reply("Ekranyň ýagtylygy sazlandy.")
        except Exception:
            self.app.reply("Ýagtylygy sazlap bolmady.")

    def start_listening(self):
        try:
            BuildVersion = self._phone_class("android.os.Build$VERSION")
            SpeechRecognizer = self._phone_class("android.speech.SpeechRecognizer")
            if BuildVersion.SDK_INT < 31:
                self.app.set_voice_status("Offline ses tanamak üçin Android 12 ýa-da täzesi gerek.")
                return
            if not SpeechRecognizer.isOnDeviceRecognitionAvailable(self.activity):
                self.app.set_voice_status("Telefonda offline ses tanamak hyzmaty ýok.")
                return
            from jnius import PythonJavaClass, java_method

            app = self.app

            class Listener(PythonJavaClass):
                __javainterfaces__ = ["android/speech/RecognitionListener"]
                __javacontext__ = "app"

                @java_method("(Landroid/os/Bundle;)V")
                def onReadyForSpeech(self, params):
                    Clock.schedule_once(
                        lambda _dt: app.set_voice_status("Diňleýärin..."), 0
                    )

                @java_method("(Landroid/os/Bundle;)V")
                def onResults(self, results):
                    matches = results.getStringArrayList(
                        "results_recognition"
                    )
                    if matches and matches.size() > 0:
                        recognized = str(matches.get(0))
                        Clock.schedule_once(
                            lambda _dt: app.submit_text(recognized), 0
                        )
                    else:
                        Clock.schedule_once(
                            lambda _dt: app.set_voice_status("Sesi tanap bilmedim."), 0
                        )

                @java_method("(I)V")
                def onError(self, error):
                    Clock.schedule_once(
                        lambda _dt: app.set_voice_status(
                            "Ses tanalmady. Türkmençe offline model gerek bolup biler."
                        ),
                        0,
                    )

                @java_method("()V")
                def onBeginningOfSpeech(self):
                    pass

                @java_method("(F)V")
                def onRmsChanged(self, value):
                    pass

                @java_method("([B)V")
                def onBufferReceived(self, value):
                    pass

                @java_method("()V")
                def onEndOfSpeech(self):
                    pass

                @java_method("(Landroid/os/Bundle;)V")
                def onPartialResults(self, value):
                    pass

                @java_method("(ILandroid/os/Bundle;)V")
                def onEvent(self, event_type, params):
                    pass

            self._listener = Listener()
            self._recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(
                self.activity
            )
            self._recognizer.setRecognitionListener(self._listener)
            intent = self.Intent("android.speech.action.RECOGNIZE_SPEECH")
            intent.putExtra("android.speech.extra.LANGUAGE", "tk-TM")
            intent.putExtra("android.speech.extra.LANGUAGE_PREFERENCE", "tk-TM")
            self._recognizer.startListening(intent)
        except Exception:
            self.app.set_voice_status("Offline ses hyzmatyny başlap bolmady.")


class AynaApp(App):
    def build(self):
        self.title = "Aýna"
        root = BoxLayout(
            orientation="vertical",
            padding=(dp(17), dp(17), dp(17), dp(12)),
            spacing=dp(11),
        )
        with root.canvas.before:
            Color(0.055, 0.047, 0.09, 1)
            self._background = Rectangle(pos=root.pos, size=root.size)
        root.bind(
            pos=lambda widget, value: setattr(self._background, "pos", value),
            size=lambda widget, value: setattr(self._background, "size", value),
        )

        header = ColorPanel(
            (0.12, 0.095, 0.19, 1),
            radius=22,
            orientation="horizontal",
            padding=(dp(13), dp(9)),
            spacing=dp(11),
            size_hint_y=None,
            height=dp(68),
        )
        avatar = AnchorLayout(size_hint=(None, 1), width=dp(48))
        with avatar.canvas.before:
            Color(0.39, 0.29, 0.64, 1)
            self._avatar = Ellipse()
        avatar.bind(
            pos=lambda widget, value: setattr(
                self._avatar, "pos", (value[0], value[1] + dp(2))
            ),
            size=lambda widget, value: setattr(
                self._avatar, "size", (dp(44), dp(44))
            ),
        )
        avatar_label = Label(
            text="A",
            font_size="22sp",
            bold=True,
            color=(1, 1, 1, 1),
            size_hint=(None, None),
            size=(dp(44), dp(44)),
        )
        avatar.add_widget(avatar_label)
        header.add_widget(avatar)
        identity = BoxLayout(orientation="vertical", spacing=dp(1))
        identity.add_widget(
            Label(
                text="Aýna",
                font_size="21sp",
                bold=True,
                color=(0.98, 0.96, 1, 1),
                halign="left",
                valign="middle",
                size_hint_y=None,
                height=dp(29),
                text_size=(None, None),
            )
        )
        identity.add_widget(
            Label(
                text="ŞAHSY TÜRKMENÇE KÖMEKÇI",
                font_size="9sp",
                color=(0.69, 0.64, 0.77, 1),
                halign="left",
                valign="middle",
                size_hint_y=None,
                height=dp(17),
                text_size=(None, None),
            )
        )
        header.add_widget(identity)
        self.voice_status = Label(
            text="",
            size_hint=(None, None),
            size=(dp(62), dp(25)),
            font_size="9sp",
            bold=True,
            color=(0.62, 0.94, 0.77, 1),
        )
        header.add_widget(self.voice_status)
        self.header_status = self.voice_status
        root.add_widget(header)

        greeting = ColorPanel(
            (0.20, 0.15, 0.31, 1),
            radius=19,
            orientation="vertical",
            padding=(dp(15), dp(10)),
            size_hint_y=None,
            height=dp(67),
        )
        greeting.add_widget(
            Label(
                text="Näme kömek gerek?",
                color=(0.98, 0.96, 1, 1),
                font_size="17sp",
                bold=True,
                halign="left",
                valign="middle",
                size_hint_y=None,
                height=dp(26),
            )
        )
        greeting.add_widget(
            Label(
                text="Buýruklaryňyz telefonda işlenýär — internet gerek däl.",
                color=(0.78, 0.73, 0.86, 1),
                font_size="11sp",
                halign="left",
                valign="middle",
                size_hint_y=None,
                height=dp(18),
            )
        )
        root.add_widget(greeting)

        shortcuts = BoxLayout(
            orientation="horizontal",
            size_hint_y=None,
            height=dp(37),
            spacing=dp(7),
        )
        for title, command in (
            ("◷  SAGAT", "Sagat näçe?"),
            ("♫  MULTIK", "Aýna, multik çat"),
            ("◉  KÖMEK", "Kömek"),
        ):
            shortcuts.add_widget(
                SoftButton(
                    (0.17, 0.14, 0.25, 1),
                    text_color=(0.85, 0.80, 0.93, 1),
                    text=title,
                    font_size="9sp",
                    size_hint_x=1,
                    on_release=lambda _button, value=command: self.submit_text(value),
                )
            )
        root.add_widget(shortcuts)

        self.voice_status = Label(
            text="Söhbet başlandy",
            size_hint_y=None,
            height=dp(18),
            font_size="10sp",
            bold=True,
            color=(0.62, 0.57, 0.72, 1),
        )
        root.add_widget(self.voice_status)

        self.messages = BoxLayout(
            orientation="vertical", size_hint_y=None, spacing=dp(8)
        )
        self.messages.bind(minimum_height=self.messages.setter("height"))
        scroll = ScrollView(
            do_scroll_x=False,
            bar_width=dp(3),
            scroll_type=["bars", "content"],
            bar_color=(0.55, 0.43, 0.76, 0.7),
            bar_inactive_color=(0.35, 0.3, 0.42, 0.35),
        )
        scroll.add_widget(self.messages)
        root.add_widget(scroll)
        self.chat_scroll = scroll

        controls = BoxLayout(
            orientation="horizontal",
            size_hint_y=None,
            height=dp(58),
            spacing=dp(7),
        )
        self.input = TextInput(
            hint_text="Habaryňyzy ýazyň...",
            multiline=False,
            size_hint_x=1,
            font_size="14sp",
            padding=(dp(15), dp(17)),
            background_normal="",
            background_active="",
            background_color=(0.13, 0.11, 0.18, 1),
            foreground_color=(0.97, 0.95, 1, 1),
            hint_text_color=(0.60, 0.56, 0.66, 1),
            cursor_color=(0.76, 0.64, 1, 1),
        )
        self.input.bind(on_text_validate=lambda *_: self.submit_text())
        controls.add_widget(self.input)
        controls.add_widget(
            SoftButton(
                (0.43, 0.31, 0.71, 1),
                text="UGRAT",
                font_size="10sp",
                size_hint_x=None,
                width=dp(69),
                on_release=lambda *_: self.submit_text(),
            )
        )
        controls.add_widget(
            SoftButton(
                (0.21, 0.51, 0.42, 1),
                text="DIŇLE",
                font_size="10sp",
                size_hint_x=None,
                width=dp(67),
                on_release=lambda *_: self.phone.start_listening(),
            )
        )
        root.add_widget(controls)
        root.add_widget(
            Label(
                text="AÝNA  •  INTERNET ULANYLMAÝAR",
                color=(0.48, 0.45, 0.55, 1),
                font_size="9sp",
                size_hint_y=None,
                height=dp(15),
            )
        )
        self.phone = AndroidPhone(self)
        self.reply("Salam! Men Aýna. Buýruklary ýazyp ýa-da «Diňle» düwmesine basyp bilersiňiz.")
        return root

    def set_voice_status(self, text):
        if hasattr(self, "header_status"):
            self.header_status.text = "SES TAÝÝAR" if "taýýar" in text.lower() else "OFLAYN"
        if hasattr(self, "voice_status"):
            self.voice_status.text = text

    def submit_text(self, text=None):
        text = (text if text is not None else self.input.text).strip()
        if not text:
            return
        self.input.text = ""
        self._add_message(text, user=True)
        self.handle_command(text)

    def reply(self, text):
        self._add_message(text, user=False)
        if hasattr(self, "phone"):
            self.phone.speak(text)

    def _add_message(self, text, user):
        if not hasattr(self, "messages"):
            return
        bubble = MessageBubble(text, user)
        row = AnchorLayout(
            anchor_x="right" if user else "left",
            size_hint_y=None,
            height=bubble.height,
        )
        bubble.bind(height=lambda _widget, height: setattr(row, "height", height))
        row.add_widget(bubble)
        self.messages.add_widget(row)
        if hasattr(self, "chat_scroll"):
            Clock.schedule_once(
                lambda _dt: setattr(self.chat_scroll, "scroll_y", 0), 0.08
            )

    def handle_command(self, text):
        action, value = parse_command(text)
        if action == "reply":
            self.reply(value)
        elif action == "time":
            self.reply("Häzir sagat {}.".format(datetime.now().strftime("%H:%M")))
        elif action == "alarm":
            self.phone.set_alarm(*value)
        elif action == "alarm_help":
            self.reply("Wagty bilen aýdyň, mysal üçin: «budilnik goý 7:30».")
        elif action == "call":
            if value and not any(char.isalpha() for char in value):
                self.phone.dial(value)
            elif value:
                self.phone.find_contact(value, call=True)
            else:
                self.reply("Kimiň adyna ýa-da haýsy belgä jaň etmeli?")
        elif action == "contact":
            self.phone.find_contact(value)
        elif action == "sms":
            self.phone.compose_sms(*value)
            self.reply("SMS ýazmak üçin habar programmasy açyldy. Ugratmazdan öň barlaň.")
        elif action == "sms_help":
            self.reply("Mysal: «SMS 99999999: Salam». Ugratmazdan öň SMS programmasynda tassyklaň.")
        elif action == "battery":
            self.phone.battery_status()
        elif action == "network":
            self.phone.network_status()
        elif action == "brightness":
            self.phone.brightness(value)
        elif action == "media_next":
            self.phone.media_key(87, "Multik öňe geçirildi.")
        elif action == "media_previous":
            self.phone.media_key(88, "Multik yza geçirildi.")
        elif action == "app":
            self.phone.launch_app(*value)
        elif action == "camera":
            self.phone.open_camera()
        elif action == "help":
            self.reply(
                "Synap görüň: «Sagat näçe?», «Budilnik goý 7:30», "
                "«Jaň et [ady]», «SMS [belgi]: [habar]», «Batareýa», "
                "«Internet», «Multik çat», «Öňe geçir», «Yza geçir», "
                "«Mi Music aç», «Kamera aç», «Ýagtylygy peselt»."
            )
        else:
            self.reply("Bu buýrugy bilemok. Elýeterli buýruklary görmek üçin «kömek» diýiň.")


if __name__ == "__main__":
    AynaApp().run()
