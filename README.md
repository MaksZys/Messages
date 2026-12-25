# Moje Wiadomości

**An unofficial fork of [Fossify Messages](https://github.com/FossifyOrg/Messages), made to solve problems with the default SIM on phones with two SIM cards.**

> This is a modified version of Fossify Messages 1.10.3, changed since December 2026.
> It is not affiliated with or supported by Fossify. Please report problems with this app [here](https://github.com/MaksZys/Messages/issues), not to the authors of the original.

Moje Wiadomości ("My Messages" in Polish) is a simple SMS and MMS app without ads and without access to the internet.

## What is different from Fossify Messages

- You can set a default SIM in the app. Conversations use it unless you pick another SIM in them.
- The conversation shows clearly which SIM and carrier will send the message.
- The SIM is picked from a list, so a single accidental tap does not change it.
- Replies from notifications are sent from the right SIM.
- Scheduled messages use the SIM of their conversation.
- The size of the interface and of the message field can be changed.
- Contacts can be sent as a contact card or as text.
- The app has its own name, icon, app ID, About screen and privacy policy.

The full list is in [CHANGELOG.md](CHANGELOG.md).

## Privacy

See the [privacy policy](PRIVACY.md).

## Building

```
./gradlew assembleFossDebug
```

## License and credits

The original app was made by [Fossify](https://github.com/FossifyOrg) and [its contributors](https://github.com/FossifyOrg/Messages/graphs/contributors). Thank you! If you like the app, consider [supporting them](https://www.fossify.org).

Like the original, this fork is free software under the [GNU General Public License v3.0](LICENSE). It comes with no warranty.
