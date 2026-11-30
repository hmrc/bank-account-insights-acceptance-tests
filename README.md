
# bank-account-insights-acceptance-tests

This repository contains acceptance tests for the Bank Account Insights service built using the [api-test-runner](https://github.com/hmrc/api-test-runner) library.

## Running the tests

Prior to executing the tests ensure you have:

- Installed/configured [sm2 (service manager 2)](https://github.com/hmrc/sm2).
- Postgres DB installed locally or running in Docker.

### Start the local services

If you don't have postgres installed locally you can run it in docker using the following command

    docker run -d --rm --name postgresql -e POSTGRES_USER=postgres -e POSTGRES_PASSWORD=postgres -p 5432:5432 postgres:10.14

Start the dependent services by running the `.start_services.sh` script.

The script enables graph insights for Bank Account Insights and the test-only routes for CIP Risk.
Restart already-running services to apply these settings.

### Running specs

Execute the `run_specs.sh` script:

`./run-specs.sh`

The suites cover gateway identifying headers, direct and proxy insights, IPP relationships,
direct lookup audit events, graph insights and the published OpenAPI schemas.
Audit tests run a WireMock server on the configured `mock.server.port` (6001 locally);
Bank Account Insights must have auditing enabled and send its audit events to that port.

## License

This code is open source software licensed under the [Apache 2.0 License]("http://www.apache.org/licenses/LICENSE-2.0.html").