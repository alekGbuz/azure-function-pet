FROM mcr.microsoft.com/azure-functions/java:4-java21-appservice

ENV AzureWebJobsScriptRoot=/home/site/wwwroot \
    AzureFunctionsJobHost__Logging__Console__IsEnabled=true

COPY target/azure-functions/order-items-reserver/ /home/site/wwwroot
