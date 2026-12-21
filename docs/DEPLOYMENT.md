# Deployment on Railway

The `Dockerfile` builds one image that serves both the API and the website. It runs on any Docker host
with a MySQL 8 database. These are the steps for [Railway](https://railway.com).

1. Create a project and choose **Deploy from GitHub repo**, then this repository.
2. In the same project choose **Create > Database > MySQL**.
3. Open the SecureWatch service, then **Variables > Raw Editor**, and paste the following. Replace the
   secret with your own random text of at least 32 characters.

   ```
   DB_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true
   DB_USERNAME=${{MySQL.MYSQLUSER}}
   DB_PASSWORD=${{MySQL.MYSQLPASSWORD}}
   JWT_SECRET=replace-with-your-own-long-random-secret
   COOKIE_SECURE=true
   FORWARD_HEADERS=native
   DEMO_MODE=true
   DB_POOL_SIZE=5
   ```

4. Under **Settings > Networking** choose **Generate Domain** and use port 8080.

Railway redeploys on every push to `main`.
