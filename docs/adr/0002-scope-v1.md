# v1 scope: phone + Glance widget, Arabic/English, free, minSdk 26

v1 ships on phone with a home-screen widget (Glance); Wear OS is deferred because it is a separate app module. Arabic (RTL) and English ship together from day one, since retrofitting RTL is costly. The app is free with no ads or billing, so no Play Billing dependency shapes the architecture. minSdk is raised from the template's 24 to 26 to drop pre-notification-channel code paths. Water-only Intakes; other beverages and weather-adjusted goals are explicitly out of v1.
