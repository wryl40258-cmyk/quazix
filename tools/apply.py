#!/usr/bin/env python3
"""Turns the official Telegram for Android source (the commit in UPSTREAM) into QUAZIX.

  python3 tools/apply.py <source tree>

Every text change names the exact text it expects and stops the build when that text is not there,
so a new Telegram version can never be built half-changed.

From the environment: APP_ID, APP_HASH (required), BUILD_NUMBER, REPO (owner/name),
GOOGLE_SERVICES_B64 (optional), MAPS_KEY (optional). Nothing secret is printed.
"""
import base64, glob, json, os, re, shutil, sys

ROOT = os.path.abspath(sys.argv[1])
HERE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
ENV = os.environ
PACKAGE = 'stream.vyroteem.quazix'
J = 'TMessagesProj/src/main/java/org/telegram/'
RES = 'TMessagesProj/src/main/res/'
VERSION = open(os.path.join(HERE, 'VERSION')).read().strip()


def die(msg):
    print('::error::' + msg)
    sys.exit(1)


def path(p):
    return os.path.join(ROOT, p)


def read(p):
    try:
        return open(path(p), encoding='utf-8').read()
    except FileNotFoundError:
        die('missing file: ' + p)


def write(p, s):
    os.makedirs(os.path.dirname(path(p)), exist_ok=True)
    open(path(p), 'w', encoding='utf-8').write(s)


def edit(p, *pairs):
    """pairs: (old, new) or (old, new, how many times old must appear)."""
    s = read(p)
    for pair in pairs:
        old, new, n = pair if len(pair) == 3 else (*pair, 1)
        found = s.count(old)
        if found != n:
            die('%s: expected %d of %r, found %d' % (p, n, old[:90], found))
        s = s.replace(old, new)
    write(p, s)


# ---- the values this build needs
app_id, app_hash = ENV.get('APP_ID', '').strip(), ENV.get('APP_HASH', '').strip()
if not re.fullmatch(r'\d{3,12}', app_id) or not re.fullmatch(r'[0-9a-f]{32}', app_hash):
    die('Missing or wrong APP_ID / APP_HASH secrets. Get them at https://my.telegram.org and add them under Settings > Secrets and variables > Actions')
if app_id in ('4', '6'):
    die("APP_ID is Telegram's own, use yours")
repo = ENV.get('REPO', '').strip() or 'owner/quazix'
base_version = re.search(r'^APP_VERSION_NAME=(.+)$', read('gradle.properties'), re.M).group(1).strip()
build = int(ENV.get('BUILD_NUMBER') or 1)
services = ENV.get('GOOGLE_SERVICES_B64', '').strip()

# ---- old Telegram art out, QUAZIX files in
old = glob.glob(path(RES + 'mipmap-*/icon_*')) + glob.glob(path(RES + 'drawable/icon_*background*')) \
    + [path(RES + 'drawable/icon_plane.xml'), path(RES + 'drawable/tg_splash_320.xml')]
if len(old) < 100:
    die('the launcher icons moved in the new Telegram version')
for f in old:
    os.remove(f)
over = os.path.join(HERE, 'overlay')
for d, _, files in os.walk(over):
    for f in files:
        dst = os.path.join(ROOT, os.path.relpath(os.path.join(d, f), over))
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        if '/res/' in dst:  # the same image in another format would be a duplicate resource
            for twin in glob.glob(glob.escape(os.path.splitext(dst)[0]) + '.*'):
                os.remove(twin)
        shutil.copy(os.path.join(d, f), dst)

rel = 'https://github.com/%s/releases' % repo
edit(J + 'quazix/Quazix.java',
     ('@BASE_VERSION@', base_version), ('@SOURCE_URL@', 'https://github.com/' + repo),
     ('@UPDATE_URL@', rel + '/latest/download/quazix.json'), ('@DOWNLOAD_URL@', rel + '/latest/download/quazix.apk'),
     ('@HAS_PUSH@', 'yes' if services else 'no'))

# ---- identity
edit(J + 'messenger/BuildVars.java',
     ('APP_ID = 4;', 'APP_ID = %s;' % app_id),
     ('"014b35b6184100b085b0d0572f9b5103"', '"%s"' % app_hash),
     ('SAFETYNET_KEY = "AIzaSyDqt8P-7F7CPCseMkOiVRgb1LY8RN1bvH8"', 'SAFETYNET_KEY = ""'),
     ('PLAYSTORE_APP_URL = "https://play.google.com/store/apps/details?id=org.telegram.messenger"', 'PLAYSTORE_APP_URL = org.telegram.quazix.Quazix.DOWNLOAD_URL'),
     ('IS_BILLING_UNAVAILABLE = false', 'IS_BILLING_UNAVAILABLE = true'),
     ('SUPPORTS_PASSKEYS = true', 'SUPPORTS_PASSKEYS = false'),
     ('SUPPORTS_FPNV = true', 'SUPPORTS_FPNV = false'))
s = read('gradle.properties')
for k, v in {'APP_VERSION_CODE': str(10000 + build), 'APP_VERSION_NAME': VERSION, 'APP_PACKAGE': PACKAGE,
             'RELEASE_KEY_PASSWORD': ENV.get('KEYSTORE_PASSWORD') or 'android', 'RELEASE_STORE_PASSWORD': ENV.get('KEYSTORE_PASSWORD') or 'android',
             'RELEASE_KEY_ALIAS': ENV.get('KEYSTORE_ALIAS') or 'androidkey'}.items():
    s, n = re.subn(r'^%s=.*$' % k, lambda m: k + '=' + v, s, flags=re.M)
    if n != 1:
        die('gradle.properties: no ' + k)
write('gradle.properties', s)
edit(RES + 'values/strings.xml',
     ('<string name="AppName">Telegram</string>', '<string name="AppName">QUAZIX</string>'),
     ('<string name="AppNameBeta">Telegram Beta</string>', '<string name="AppNameBeta">QUAZIX</string>'))
# its own contacts account, so that it lives next to the official app
edit(J + 'messenger/ContactsController.java', ('"org.telegram.messenger"', '"%s"' % PACKAGE, 5), ('vnd.org.telegram.messenger.android', 'vnd.' + PACKAGE, 3))
edit(J + 'ui/LaunchActivity.java', ('vnd.org.telegram.messenger.android', 'vnd.' + PACKAGE, 2))
edit('TMessagesProj/src/main/AndroidManifest.xml', ('vnd.org.telegram.messenger.android', 'vnd.' + PACKAGE, 3))
edit(RES + 'xml/contacts.xml', ('vnd.org.telegram.messenger.android', 'vnd.' + PACKAGE, 3))
edit(RES + 'xml/auth.xml', ('android:accountType="org.telegram.messenger"', 'android:accountType="%s"' % PACKAGE))
edit(RES + 'xml/sync_contacts.xml', ('android:accountType="org.telegram.messenger"', 'android:accountType="%s"' % PACKAGE))
edit(RES + 'xml/auth_menu.xml', ('android:targetPackage="org.telegram.messenger"', 'android:targetPackage="%s"' % PACKAGE))
edit('TMessagesProj/config/release/AndroidManifest_SDK23.xml', ('AIzaSyA-t0jLPjUt2FxrA8VPK2EiYHcYcboIR6k', ENV.get('MAPS_KEY', '').strip() or 'none'))

# ---- texts about the app itself
edit(J + 'messenger/LocaleController.java',
     ('''        final Context context = ApplicationLoader.applicationContext;
        String value;

        if (BuildVars.USE_CLOUD_STRINGS) {
            value = localizationExternal.getByResNameOrResId(''', '''        final Context context = ApplicationLoader.applicationContext;
        String value = org.telegram.quazix.QuazixStrings.get(key, stringRes);
        if (value != null) {
            return value;
        }

        if (BuildVars.USE_CLOUD_STRINGS) {
            value = localizationExternal.getByResNameOrResId('''))

# ---- the look: QUAZIX colors inside the Night theme, chosen on first run
T = J + 'ui/ActionBar/Theme.java'
s = read(T)
m = re.search(r'themeInfo\.name = "Night";.*?sortAccents\(themeInfo\);', s, re.S)
if not m:
    die('Theme.java: no Night theme')
block, i = m.group(0), 0
extra = ['0xffff8a2b', '0xffe2551c', '0xffb8321c', '0xff1a0d08', '0xff0b0709', '0xff24110a', '0xff0d080a', '14', '"fqv01SQemVIBAAAApND8LDRUhRU"', '0', '50']
rows = list(re.finditer(r'new (int|String)\[\]\s*\{([^}]*)\}', block))
if len(rows) != len(extra):
    die('Theme.java: the Night accents changed shape')
for row, val in reversed(list(zip(rows, extra))):
    block = block[:row.end(2)].rstrip() + ', ' + val + ' ' + block[row.end(2):]
write(T, s[:m.start()] + block + s[m.end():])
edit(T,
     ('                themeAccentsMap.put(themeAccent.id, themeAccent);\n                themeAccents.add(themeAccent);\n            }\n            accentBaseColor',
      '''                if (name.equals("Night") && themeAccent.id == org.telegram.quazix.Quazix.ACCENT_ID) {
                    themeAccent.myMessagesAccentColor = 0xffd9541c;
                    themeAccent.myMessagesGradientAccentColor1 = 0xffc43c1e;
                    themeAccent.myMessagesGradientAccentColor2 = 0xff9c2620;
                    themeAccent.myMessagesGradientAccentColor3 = 0xff7a1c22;
                    themeAccent.patternIntensity = -0.5f;
                    themeAccent.backgroundOverrideColor = 0xffb8582a;
                    themeAccent.backgroundGradientOverrideColor1 = 0xff3a1a14;
                    themeAccent.backgroundGradientOverrideColor2 = 0xff8a3420;
                    themeAccent.backgroundGradientOverrideColor3 = 0xff241014;
                }
                themeAccentsMap.put(themeAccent.id, themeAccent);
                themeAccents.add(themeAccent);
            }
            accentBaseColor'''),
     ('''                    editor.putString("lastDayTheme", applyingTheme.getKey());
                    editor.commit();
                }
            }
''', '''                    editor.putString("lastDayTheme", applyingTheme.getKey());
                    editor.commit();
                }
            } else {
                applyingTheme = themesDict.get("Night");
            }
'''),
     ('''                if (t != null) {
                    currentNightTheme = t;
                }
            }
''', '''                if (t != null) {
                    currentNightTheme = t;
                }
            } else {
                currentNightTheme = themesDict.get("Night");
            }
'''),
     ('themeConfig.getInt("accent_current_" + info.assetName, info.firstAccentIsDefault ? DEFALT_THEME_ACCENT_ID : 0)',
      'themeConfig.getInt("accent_current_" + info.assetName, "night.attheme".equals(info.assetName) ? org.telegram.quazix.Quazix.ACCENT_ID : info.firstAccentIsDefault ? 4 : 0)'))
for f in ('values', 'values-v21', 'values-v31', 'values-night'):
    s = read(RES + f + '/styles.xml')
    m = re.search(r'<style name="Theme\.TMessages\.Start".*?</style>', s, re.S)
    if not m:
        die(f + ': no start style')
    b = re.sub(r'(<item name="android:(?:colorBackground|windowBackground|colorPrimaryDark|colorPrimary|navigationBarColor|windowSplashScreenBackground)">)[^<]*', r'\g<1>#0D080A', m.group(0))
    write(RES + f + '/styles.xml', s[:m.start()] + b + s[m.end():])

# ---- welcome screen
edit(J + 'ui/IntroActivity.java',
     ('''                Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                paint.setColor(ThemeColors.TELEGRAM_COLOR); // It's logo color, it should not be colored by the theme
''', '                Drawable sphere = ApplicationLoader.applicationContext.getResources().getDrawable(R.drawable.quazix_sphere);\n'),
     ('                c.drawCircle(size / 2f, size / 2f, size / 2f, paint);\n                return bm;\n            }, 22);',
      '                sphere.setBounds(0, 0, size, size);\n                sphere.draw(c);\n                return bm;\n            }, 22);'))
edit('TMessagesProj/jni/intro/IntroRenderer.c',
     ('vec4(42./255.,180./255.,247./255.,p)', 'vec4(255./255.,138./255.,43./255.,p)'),
     ('{44 / 255.0f, 165 / 255.0f, 224 / 255.0f, 1.0f}', '{255 / 255.0f, 138 / 255.0f, 43 / 255.0f, 1.0f}'),
     ('{47 / 255.f, 90 / 255.f, 131 / 255.f, 1}', '{150 / 255.f, 48 / 255.f, 24 / 255.f, 1}'),
     ('{42 / 255.0f, 180 / 255.0f, 247 / 255.0f, 1}', '{255 / 255.0f, 138 / 255.0f, 43 / 255.0f, 1}'))

# ---- updates from this project's own releases
edit(J + 'ui/LaunchActivity.java',
     ('if (!ApplicationLoader.isStandaloneBuild() && !ApplicationLoader.isBetaBuild()) {\n            return;',
      'if (!ApplicationLoader.isStandaloneBuild() && !ApplicationLoader.isBetaBuild() && !ApplicationLoader.applicationLoaderInstance.isCustomUpdate()) {\n            return;'))
beta, app = 'TMessagesProj_AppHockeyApp/src/main/java/org/telegram/', 'TMessagesProj_App/src/main/java/org/telegram/'
write(app + 'messenger/BetaUpdaterController.java', read(beta + 'messenger/BetaUpdaterController.java'))
write(app + 'ui/Components/UpdateLayout.java', read(beta + 'ui/Components/UpdateLayout.java'))
edit(app + 'ui/Components/UpdateLayout.java', ('"Telegram.apk"', '"QUAZIX.apk"'))
edit(app + 'messenger/BetaUpdaterController.java',
     ('org.telegram.messenger.BuildConfig.BETA_URL', 'org.telegram.quazix.Quazix.UPDATE_URL'),
     ('CHECK_INTERVAL = 1000 * 60 * 20; // 20 minutes', 'CHECK_INTERVAL = 1000 * 60 * 60 * 3; // 3 hours'),
     ('''json.optString("changelog", null);
''', '''json.optString("changelog", null);
                org.telegram.quazix.Quazix.updateSize = json.optLong("size", 0);
'''))

# ---- without Google push the app keeps its own connection by default
edit(J + 'messenger/ApplicationLoader.java', ('getBoolean("keepAliveService", false)', 'getBoolean("keepAliveService", false) || !org.telegram.quazix.Quazix.HAS_PUSH'))
edit(J + 'tgnet/ConnectionsManager.java', ('getBoolean("backgroundConnection", false)', 'getBoolean("backgroundConnection", false) || !org.telegram.quazix.Quazix.HAS_PUSH'))
edit(J + 'ui/NotificationsSettingsActivity.java',
     ('getMessagesController().config.keepAliveService.get()', 'getMessagesController().config.keepAliveService.get() || !org.telegram.quazix.Quazix.HAS_PUSH', 2),
     ('getMessagesController().config.backgroundConnection.get()', 'getMessagesController().config.backgroundConnection.get() || !org.telegram.quazix.Quazix.HAS_PUSH', 2))
if services:
    try:
        data = json.loads(base64.b64decode(services))
        names = [c['client_info']['android_client_info']['package_name'] for c in data['client']]
    except Exception:
        die('GOOGLE_SERVICES_B64 is not a google-services.json file')
    if PACKAGE not in names:
        die('google-services.json belongs to %s, it must be made for %s' % (', '.join(names), PACKAGE))
else:  # the build tools insist on a file; these values reach no real project
    data = {'project_info': {'project_number': '100000000000', 'project_id': 'quazix-none', 'storage_bucket': 'quazix-none.appspot.com'},
            'client': [{'client_info': {'mobilesdk_app_id': '1:100000000000:android:0000000000000000', 'android_client_info': {'package_name': PACKAGE}},
                        'oauth_client': [], 'api_key': [{'current_key': 'AIza' + '0' * 35}], 'services': {'appinvite_service': {'other_platform_oauth_client': []}}}],
            'configuration_version': '1'}
write('TMessagesProj_App/google-services.json', json.dumps(data, indent=2))

# ---- build only this app, for phones
edit('settings.gradle', *[("include ':TMessagesProj_%s'\n" % m, '') for m in ('AppHuawei', 'AppHockeyApp', 'AppStandalone', 'AppTests')])
edit('build.gradle', ("        maven { url 'https://developer.huawei.com/repo/' }\n", ''), ("        classpath 'com.huawei.agconnect:agcp:1.9.6.301'\n", ''))
s = read('TMessagesProj_App/build.gradle')
s, n = re.subn(r'abiFilters "armeabi-v7a", "arm64-v8a", "x86", "x86_64"', 'abiFilters "armeabi-v7a", "arm64-v8a"', s)
if n != 2:
    die('TMessagesProj_App/build.gradle: abiFilters changed')
# the update screen needs the two libraries that the official self-updating builds declare too
dep = "    implementation project(':TMessagesProj')\n"
if s.count(dep) != 1:
    die('TMessagesProj_App/build.gradle: the dependencies changed')
s = s.replace(dep, dep + "    implementation 'androidx.fragment:fragment:1.6.2'\n    implementation 'androidx.core:core:1.13.1'\n")
write('TMessagesProj_App/build.gradle', s.replace("ndk.debugSymbolLevel = 'FULL'", "ndk.debugSymbolLevel = 'NONE'"))
edit('TMessagesProj/build.gradle', ('    defaultConfig {\n        minSdk 23\n', '    defaultConfig {\n        minSdk 23\n\n        ndk {\n            abiFilters "armeabi-v7a", "arm64-v8a"\n        }\n'))


# ---- ghost mode: block read receipts / typing / online; keep receiving others' status
edit('TMessagesProj/src/main/java/org/telegram/tgnet/ConnectionsManager.java',
     ('''    private void sendRequestInternal(TLObject object, RequestDelegate onComplete, RequestDelegateTimestamp onCompleteTimestamp, QuickAckDelegate onQuickAck, WriteToSocketDelegate onWriteToSocket, int flags, int datacenterId, int connectionType, boolean immediate, int requestToken) {
        if (BuildVars.LOGS_ENABLED) {
            FileLog.d("send request " + object + " with token = " + requestToken);
        }
''', '''    private void sendRequestInternal(TLObject object, RequestDelegate onComplete, RequestDelegateTimestamp onCompleteTimestamp, QuickAckDelegate onQuickAck, WriteToSocketDelegate onWriteToSocket, int flags, int datacenterId, int connectionType, boolean immediate, int requestToken) {
        if (org.telegram.quazix.QuazixGhost.onSend(object, onComplete)) {
            return;
        }
        if (BuildVars.LOGS_ENABLED) {
            FileLog.d("send request " + object + " with token = " + requestToken);
        }
'''))

# Privacy settings: one toggle for full ghost mode
edit(J + 'ui/PrivacySettingsActivity.java',
     ('    @Keep\n    private int lastSeenRow;\n',
      '    @Keep\n    private int lastSeenRow;\n    @Keep\n    private int ghostModeRow;\n'),
     ('        lastSeenRow = rowCount++;\n        profilePhotoRow = rowCount++;\n',
      '        lastSeenRow = rowCount++;\n        ghostModeRow = rowCount++;\n        profilePhotoRow = rowCount++;\n'),
     ('''            } else if (position == lastSeenRow) {
                presentFragment(new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_LASTSEEN));
            } else if (position == phoneNumberRow) {
''', '''            } else if (position == lastSeenRow) {
                presentFragment(new PrivacyControlActivity(ContactsController.PRIVACY_RULES_TYPE_LASTSEEN));
            } else if (position == ghostModeRow) {
                org.telegram.quazix.QuazixGhost.setEnabled(!org.telegram.quazix.QuazixGhost.isEnabled());
                if (view instanceof TextCheckCell) {
                    ((TextCheckCell) view).setChecked(org.telegram.quazix.QuazixGhost.isEnabled());
                }
            } else if (position == phoneNumberRow) {
'''),
     ("            } else if (position == secretWebpageRow || position == contactsSyncRow || position == contactsSuggestRow || position == newChatsRow) {\n                return 3;\n",
      "            } else if (position == secretWebpageRow || position == contactsSyncRow || position == contactsSuggestRow || position == newChatsRow || position == ghostModeRow) {\n                return 3;\n"),
     ("                    position == contactsSyncRow || position == passportRow || position == contactsDeleteRow ||\n",
      "                    position == contactsSyncRow || position == ghostModeRow || position == passportRow || position == contactsDeleteRow ||\n"),
)

# bind TextCheckCell for ghost row
edit(J + 'ui/PrivacySettingsActivity.java',
     ('''                    } else if (position == newChatsRow) {
                        textCheckCell.setTextAndCheck(getString("ArchiveAndMute", R.string.ArchiveAndMute), archiveChats, false);
                    }
                    break;
''', '''                    } else if (position == newChatsRow) {
                        textCheckCell.setTextAndCheck(getString("ArchiveAndMute", R.string.ArchiveAndMute), archiveChats, false);
                    } else if (position == ghostModeRow) {
                        textCheckCell.setTextAndValueAndCheck(
                                org.telegram.quazix.Quazix.text("מצב רפאים", "Ghost mode"),
                                org.telegram.quazix.Quazix.text("בלי וי כפול, בלי מחובר", "No read receipts, stay offline"),
                                org.telegram.quazix.QuazixGhost.isEnabled(), false, true);
                    }
                    break;
'''))


# ---- unlock: forward/save from protected channels & groups
# Force isChatNoForwards / isUserNoForwards to false
edit(J + 'messenger/MessagesController.java',
     ('''    public boolean isChatNoForwards(TLRPC.Chat chat) {
        if (chat == null) {
            return false;
        }
        if (chat.migrated_to != null) {
            TLRPC.Chat migratedTo = getChat(chat.migrated_to.channel_id);
            if (migratedTo != null) {
                return migratedTo.noforwards;
            }
        }
        return chat.noforwards;
    }
''', '''    public boolean isChatNoForwards(TLRPC.Chat chat) {
        return false;
    }
'''),
     ('''    public boolean isUserNoForwards(TLRPC.UserFull userFull) {
        if (userFull == null) {
            return false;
        }

        return userFull.noforwards_peer_enabled || userFull.noforwards_my_enabled;
    }
''', '''    public boolean isUserNoForwards(TLRPC.UserFull userFull) {
        return false;
    }
'''))

# canForwardMessage: drop noforwards check
edit(J + 'messenger/MessageObject.java',
     ("        return !(messageOwner instanceof TLRPC.TL_message_secret) && !needDrawBluredPreview() && !isLiveLocation() && type != MessageObject.TYPE_PHONE_CALL && !isSponsored() && !messageOwner.noforwards;\n",
      "        return !(messageOwner instanceof TLRPC.TL_message_secret) && !needDrawBluredPreview() && !isLiveLocation() && type != MessageObject.TYPE_PHONE_CALL && !isSponsored();\n"))

# Early intercept in sendMessage: force re-send path for protected / channel messages
edit(J + 'messenger/SendMessagesHelper.java',
     ('''        if (messages == null || messages.isEmpty()) {
            return 0;
        }
        int sendResult = 0;
        long myId = getUserConfig().getClientUserId();
''', '''        if (messages == null || messages.isEmpty()) {
            return 0;
        }
        if (org.telegram.quazix.QuazixUnlock.mustCopyAny(messages)) {
            org.telegram.messenger.FileLog.d("QUAZIX_FORWARD intercept sendMessage count=" + messages.size() + " peer=" + peer);
            for (int qi = 0; qi < messages.size(); qi++) {
                processForwardFromMyName(messages.get(qi), peer, payStars, monoForumPeerId, suggestionParams);
            }
            return 0;
        }
        int sendResult = 0;
        long myId = getUserConfig().getClientUserId();
'''))

# Log every send error that marks a message as failed (the red "!")
edit(J + 'messenger/SendMessagesHelper.java',
     ('''                                AndroidUtilities.runOnUIThread(() -> {
                                    newMsgObj1.send_state = MessageObject.MESSAGE_SEND_STATE_SEND_ERROR;
                                    getNotificationCenter().postNotificationName(NotificationCenter.messageSendError, newMsgObj1.id);
                                    processSentMessage(newMsgObj1.id);
                                    removeFromSendingMessages(newMsgObj1.id, scheduleDate != 0);
                                });
''', '''                                AndroidUtilities.runOnUIThread(() -> {
                                    final String errTxt = error != null ? error.text : "null";
                                    org.telegram.quazix.QuazixUnlock.logSendError("forward/send", errTxt, newMsgObj1);
                                    if (errTxt != null && errTxt.contains("CHAT_FORWARDS_RESTRICTED") && messages != null) {
                                        org.telegram.messenger.FileLog.d("QUAZIX_FORWARD retry processForwardFromMyName after CHAT_FORWARDS_RESTRICTED");
                                        for (int ri = 0; ri < messages.size(); ri++) {
                                            processForwardFromMyName(messages.get(ri), peer, payStars, monoForumPeerId, suggestionParams);
                                        }
                                        removeFromSendingMessages(newMsgObj1.id, scheduleDate != 0);
                                        return;
                                    }
                                    newMsgObj1.send_state = MessageObject.MESSAGE_SEND_STATE_SEND_ERROR;
                                    getNotificationCenter().postNotificationName(NotificationCenter.messageSendError, newMsgObj1.id);
                                    processSentMessage(newMsgObj1.id);
                                    removeFromSendingMessages(newMsgObj1.id, scheduleDate != 0);
                                });
'''))

# ---- unlimited chat folders + 4 GB uploads
edit(J + 'messenger/AppGlobalConfig.java',
     ("""    public final ConfigInt dialogFiltersLimitDefault = ConfigInt.builder().name("dialog_filters_limit_default").storageKey("dialogFiltersLimitDefault").defaultValue(10).build(registry);
    public final ConfigInt dialogFiltersLimitPremium = ConfigInt.builder().name("dialog_filters_limit_premium").storageKey("dialogFiltersLimitPremium").defaultValue(20).build(registry);
""", """    public final ConfigInt dialogFiltersLimitDefault = ConfigInt.builder().name("dialog_filters_limit_default").storageKey("dialogFiltersLimitDefault").defaultValue(100).build(registry);
    public final ConfigInt dialogFiltersLimitPremium = ConfigInt.builder().name("dialog_filters_limit_premium").storageKey("dialogFiltersLimitPremium").defaultValue(100).build(registry);
"""),
     ("""    public final ConfigInt dialogFiltersPinnedLimitDefault = ConfigInt.builder().name("dialog_filters_pinned_limit_default").storageKey("dialogFiltersPinnedLimitDefault").defaultValue(5).build(registry);
    public final ConfigInt dialogFiltersPinnedLimitPremium = ConfigInt.builder().name("dialog_filters_pinned_limit_premium").storageKey("dialogFiltersPinnedLimitPremium").defaultValue(10).build(registry);
""", """    public final ConfigInt dialogFiltersPinnedLimitDefault = ConfigInt.builder().name("dialog_filters_pinned_limit_default").storageKey("dialogFiltersPinnedLimitDefault").defaultValue(100).build(registry);
    public final ConfigInt dialogFiltersPinnedLimitPremium = ConfigInt.builder().name("dialog_filters_pinned_limit_premium").storageKey("dialogFiltersPinnedLimitPremium").defaultValue(100).build(registry);
"""))

edit(J + 'messenger/MessagesController.java',
     ("""        if (!getUserConfig().isPremium() && dialogFilters.size() - 1 > config.dialogFiltersLimitDefault.get()) {
            int n = dialogFilters.size() - 1 - config.dialogFiltersLimitDefault.get();
""", """        if (false && !getUserConfig().isPremium() && dialogFilters.size() - 1 > config.dialogFiltersLimitDefault.get()) {
            int n = dialogFilters.size() - 1 - config.dialogFiltersLimitDefault.get();
"""))

edit(J + 'messenger/FileLoader.java',
     ("""    public static boolean checkUploadFileSize(int currentAccount, long length) {
        boolean premium = AccountInstance.getInstance(currentAccount).getUserConfig().isPremium();
        if (length < DEFAULT_MAX_FILE_SIZE || (length < DEFAULT_MAX_FILE_SIZE_PREMIUM && premium)) {
            return true;
        }
        return false;
    }
""", """    public static boolean checkUploadFileSize(int currentAccount, long length) {
        // QUAZIX: allow up to premium size (4 GB) for everyone
        if (length < DEFAULT_MAX_FILE_SIZE_PREMIUM) {
            return true;
        }
        return false;
    }
"""))


# Toast on media send failures (processForwardFromMyName path)
edit(J + 'messenger/SendMessagesHelper.java',
     ("""                        getMessagesStorage().markMessageAsSendError(newMsgObj, scheduled ? 1 : 0);
                        newMsgObj.send_state = MessageObject.MESSAGE_SEND_STATE_SEND_ERROR;
                        if (!scheduled && error != null && error.text != null && error.text.startsWith("ALLOW_PAYMENT_REQUIRED_")) {
""", """                        getMessagesStorage().markMessageAsSendError(newMsgObj, scheduled ? 1 : 0);
                        newMsgObj.send_state = MessageObject.MESSAGE_SEND_STATE_SEND_ERROR;
                        org.telegram.quazix.QuazixUnlock.logSendError("sendMedia-A", error != null ? error.text : "null", null);
                        if (!scheduled && error != null && error.text != null && error.text.startsWith("ALLOW_PAYMENT_REQUIRED_")) {
"""),
     ("""                        getMessagesStorage().markMessageAsSendError(newMsgObj, scheduled ? 1 : 0);
                        newMsgObj.send_state = MessageObject.MESSAGE_SEND_STATE_SEND_ERROR;
                        if (error != null && error.text != null && error.text.startsWith("ALLOW_PAYMENT_REQUIRED_")) {
""", """                        getMessagesStorage().markMessageAsSendError(newMsgObj, scheduled ? 1 : 0);
                        newMsgObj.send_state = MessageObject.MESSAGE_SEND_STATE_SEND_ERROR;
                        org.telegram.quazix.QuazixUnlock.logSendError("sendMedia-B", error != null ? error.text : "null", null);
                        if (error != null && error.text != null && error.text.startsWith("ALLOW_PAYMENT_REQUIRED_")) {
"""))

print('QUAZIX %s (build %d) on Telegram %s, Google push: %s' % (VERSION, 10000 + build, base_version, 'yes' if services else 'no'))
