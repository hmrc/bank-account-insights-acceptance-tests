/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.api.specs

import uk.gov.hmrc.test.api.testdata.BankAccounts.{RISKY_ACCOUNT, UNKNOWN_ACCOUNT}

class BankAccountInsightsProxySpec extends BaseSpec {

  Feature("[BAIP-1] - Check the bank account insights API through proxy") {
    Seq("check/insights", "bank-account-insights/check/insights").zipWithIndex.foreach { case (route, index) =>
      Scenario(s"[BAIP.1.${index * 2 + 1}] - Get risk information for a watchlisted bank account using $route") {
        Given("a bank account that is on the watchlist")

        When(s"I use the proxy $route API")
        val response = postBankAccountRequest(s"$ippProxyUrl/$route", RISKY_ACCOUNT, gatewayRequestHeaders *)

        Then("the risk score is 100 with reason ACCOUNT_ON_WATCH_LIST")
        validateBankAccountRiskResponse(response, 100, "ACCOUNT_ON_WATCH_LIST")
      }

      Scenario(s"[BAIP.1.${index * 2 + 2}] - Get risk information for an unknown bank account using $route") {
        Given("a bank account that is not on the watchlist")

        When(s"I use the proxy $route API")
        val response = postBankAccountRequest(s"$ippProxyUrl/$route", UNKNOWN_ACCOUNT, gatewayRequestHeaders *)

        Then("the risk score is 0 with reason ACCOUNT_NOT_ON_WATCH_LIST")
        validateBankAccountRiskResponse(response, 0, "ACCOUNT_NOT_ON_WATCH_LIST")
      }
    }
  }
}
