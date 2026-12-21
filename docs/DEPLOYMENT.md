# Deployment on Railway

The `Dockerfile` builds one image that serves both the API and the website. It runs on any Docker host
with a MySQL 8 database. These are the steps for [Railway](https://railway.com).

**Cost: $0.** Checked in December 2026: new accounts get a 30-day trial, then can move to the Free plan,
which does not expire. Neither needs a card. The Free plan gives each service 0.5 GB of memory and
includes $5 of usage a month; if that runs out, the site stops until the next month. The settings below
keep SecureWatch inside those limits and let it sleep when nobody uses it. The first visit after a
sleep takes longer while it starts.

1. Create a project and choose **Deploy from GitHub repo**, then this repository (or paste its public URL).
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
   SERVER_TOMCAT_REMOTEIP_REMOTE_IP_HEADER=X-Real-IP
   DEMO_MODE=true
   DB_POOL_SIZE=5
   SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE=0
   SPRING_DATASOURCE_HIKARI_IDLE_TIMEOUT=60000
   ```

   `X-Real-IP` is where Railway puts the visitor's address. Without that line every visitor appears to
   come from Railway's own proxy and shares one login limit. `JWT_SECRET` may be left out: a random key
   is then made at each start, so people sign in again after a restart.

4. Under **Settings > Networking** choose **Generate Domain** and use port 8080.
5. When the trial ends, open Railway's **Plans** page, choose **Free** and redeploy.

If Railway's GitHub App has access to the repository, it redeploys on every push to `main`. If you pasted
the public URL instead, a push does not redeploy. Changing a variable and choosing **Deploy** builds the latest commit.
