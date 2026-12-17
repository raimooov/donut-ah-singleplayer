# Donut AH (Singleplayer) - Fabric 26.3

Buyruqlar:
  /ah               - auksionni ochadi (bosib sotib olasiz; o'z e'loningizni bossangiz bekor qilinadi)
  /ah sell <narx>   - qo'ldagi narsani auksionga qo'yadi
  /bal              - balans

Botlar har 10-60 soniyada tasodifiy narsa e'lon qiladi (max 35 ta) va 5-25 daqiqadan keyin yo'qoladi.
Sizning e'loningiz narxi adolatli narxga yaqin bo'lsa tezroq "bot" sotib oladi.
Boshlang'ich balans: $5,000. Ma'lumotlar dunyo papkasida: donutah_balances.json, donutah_listings.json

Build (Java 25 + Gradle 9.6 kerak):
  gradle wrapper --gradle-version 9.6.0
  ./gradlew build
  -> build/libs/donut-ah-1.0.0.jar  ->  mods/ papkasiga (Fabric API 26.3 bilan)


Windows build (Java 25 kerak):
  build-windows.bat

Skript Gradle 9.6.0 ni rasmiy Gradle serveridan yuklaydi, SHA-256 ni tekshiradi,
Gradle Wrapper yaratadi va build qiladi. Tayyor JAR build\libs\ ichida bo‘ladi.
