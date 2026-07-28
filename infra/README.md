# Azure infrastructure

`main.bicep` provisions the West US 2 beta stack for `dev`, `staging`, or
`prod`: Linux Azure Functions, External ID Easy Auth, serverless Cosmos DB,
a non-public Blob container, managed-identity data access, Key Vault,
Application Insights, optional alerting, and 14-day Blob soft delete.

The Blob endpoint remains internet-routable so desktop clients can use
five-minute, HTTPS-only, single-object user-delegation SAS URLs. The container
has no anonymous access, Shared Key authorization is disabled, and the
Functions identity is the only service principal granted data-plane access.

Before deployment, replace the placeholder External ID client ID and issuer in
the selected `.bicepparam` file. Overwolf OIDC registration and package
whitelisting are manual milestone-zero dependencies; configure the resulting
provider in External ID, then map its immutable identity to the product
`accountId` claim. Do not merge identities based on email.

```sh
az bicep build --file infra/main.bicep
az deployment group what-if \
  --resource-group <resource-group> \
  --parameters infra/dev.bicepparam
```
