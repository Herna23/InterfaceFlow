# InterfaceFlow

Клиентский интерфейс для Minecraft 26.3, версия 1.2.0-rc.4.33 Fabric.
Редактор HUD, настройки инвентаря, пять тем и гардероб плащей.

## Сборка Fabric

Нужны PowerShell 7 и JDK 25 с заданным JAVA_HOME. Скрипт использует готовые локальные зависимости и сам их не скачивает.

Передайте в -Classpath через точку с запятой полный путь к клиентскому JAR Minecraft 26.3, библиотеки игры, Fabric Loader 0.19.5, модули Fabric API 0.170.0 для 26.3 из META-INF/jars и Sponge Mixin. Для каталогов с JAR используйте звёздочку. Пример для Windows:

~~~powershell
./Fabric/build.ps1 -Classpath 'D:\deps\minecraft_26.3_client.jar;D:\deps\libraries\*;D:\deps\loader.jar;D:\deps\modules\*;D:\deps\mixin\*'
~~~

Результат появится в Fabric/build. Для запуска установите Fabric Loader и Fabric API. В Fabric/qa лежат исходники игровых проверок, которые не включаются в основной JAR.

## Гардероб

CapeService содержит Cloudflare Worker. Для локальной проверки с Node.js 24:

~~~sh
cd CapeService
node test.mjs
node preview-test.mjs
~~~

Откройте созданный preview-test.html в Chrome. При успешной проверке заголовок страницы станет PASS.

Для собственного размещения настройте имя Worker и привязку CAPES к своему R2 в wrangler.jsonc. Задайте CAPE_ADMIN_KEY как секрет Worker. Адрес сервиса в OwnerCape.java и Wardrobe.java по умолчанию указывает на действующий публичный сервис InterfaceFlow. Для своего экземпляра замените оба адреса перед сборкой. Не добавляйте токены или файлы с ключами в репозиторий.
