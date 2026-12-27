import io
import unittest
from unittest.mock import patch
from uuid import uuid4
import relay


class RelayTests(unittest.TestCase):
    def setUp(self):
        relay.attempts.clear()
        relay.recent.clear()
        relay.pending.clear()
        self.env = {"REPORT_FROM": "app@example.org", "REPORT_TO": "admin@example.org",
                    "SMTP_HOST": "mail.example.org", "SMTP_USER": "app", "SMTP_PASSWORD": "dummy"}
        self.id = str(uuid4())

    def call(self, text="گزارش آزمایشی", **kwargs):
        body = text.encode("utf8") if isinstance(text, str) else text
        env = {"PATH_INFO": "/v1/reports", "REQUEST_METHOD": "POST",
               "CONTENT_TYPE": "text/plain; charset=utf-8", "HTTP_X_REPORT_ID": self.id,
               "CONTENT_LENGTH": str(len(body)), "wsgi.input": io.BytesIO(body)}
        env.update(kwargs)
        result = []
        relay.application(env, lambda s, h: result.append((int(s[:3]), dict(h))))
        self.assertEqual(result[0][0] == 204, result[0][1].get("X-Fincket-Report") == "accepted")
        return result[0][0]

    def test_fixed_headers_and_utf8(self):
        with patch.dict(relay.environ, self.env), patch("relay.smtplib.SMTP_SSL") as connect:
            smtp = connect.return_value
            smtp.send_message.return_value = {}
            self.assertEqual(self.call("آزمون\nTo: other@example.org\nSubject: hi"), 204)
            message = smtp.send_message.call_args.args[0]
            self.assertEqual(message["Subject"], "Fincket Report")
            self.assertEqual(message["From"], self.env["REPORT_FROM"])
            self.assertEqual(message["To"], self.env["REPORT_TO"])
            self.assertEqual(smtp.send_message.call_args.kwargs["to_addrs"], [self.env["REPORT_TO"]])
            self.assertIn("آزمون", message.get_content())
            self.assertNotIn("Bcc", message)
            smtp.login.assert_called_once()
            smtp.close.assert_called_once()

    def test_validation(self):
        with patch("relay.deliver") as send:
            for content in [" ", "a"*2001, b"\xff", "a\x00", "a"*9000]:
                self.assertIn(self.call(content), (400, 413))
            self.assertEqual(self.call(CONTENT_LENGTH="1000"), 400)
            self.assertEqual(self.call(HTTP_X_REPORT_ID="foo"), 400)
            self.assertEqual(self.call(REQUEST_METHOD="GET"), 405)
            self.assertEqual(self.call(CONTENT_TYPE="application/json"), 415)
            self.assertEqual(self.call(PATH_INFO="/"), 404)
            send.assert_not_called()

    def test_failure_retry_and_repeat(self):
        with patch("relay.deliver", side_effect=[OSError(), None]) as send:
            self.assertEqual(self.call(), 503)
            self.assertEqual(self.call(), 204)
            self.assertEqual(self.call(), 204)
            self.assertEqual(send.call_count, 2)

    def test_rate_limit(self):
        with patch("relay.deliver") as send:
            for n in range(20):
                self.assertEqual(self.call(str(n)), 204)
            self.assertEqual(self.call("more"), 429)
            self.assertEqual(send.call_count, 20)

    def test_missing_config(self):
        with patch.dict(relay.environ, {}, clear=True):
            self.assertEqual(self.call(), 503)

    def test_rejected_recipient(self):
        with patch.dict(relay.environ, self.env), patch("relay.smtplib.SMTP_SSL") as connect:
            connect.return_value.send_message.return_value = {"admin@example.org": "refused"}
            self.assertEqual(self.call(), 503)


if __name__ == "__main__":
    unittest.main()
