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

import play.api.libs.json.Json
import uk.gov.hmrc.test.api.conf.TestConfiguration
import uk.gov.hmrc.test.api.testdata.AccountRelationships.{RISKY_ACCOUNT_RELATIONSHIPS, UNKNOWN_ACCOUNT_RELATIONSHIPS}
import uk.gov.hmrc.test.api.testdata.BankAccounts.{RISKY_ACCOUNT, UNKNOWN_ACCOUNT}

class BankAccountIppProxySpec extends BaseSpec {

  val checkAccountURL: String          = s"$ippProxyUrl/ipp"
  val checkAccountURLWithRoute: String = s"$ippProxyUrl/bank-account-insights/ipp"
  val requestHeaders                   = Seq("User-Agent" -> TestConfiguration.userAgent)

  val ACCOUNT_ON_WATCH_LIST     = "ACCOUNT_ON_WATCH_LIST"
  val ACCOUNT_NOT_ON_WATCH_LIST = "ACCOUNT_NOT_ON_WATCH_LIST"

  val expectedRiskyAccountRelationships   = Seq(Json.parse(RISKY_ACCOUNT_RELATIONSHIPS))
  val expectedUnknownAccountRelationships = Seq(Json.parse(UNKNOWN_ACCOUNT_RELATIONSHIPS))

  Feature("[IPP-1] - Check the bank account IPP API through proxy") {

    Scenario("[IPP.1.1] - Get IPP and risk information for a bank account on the risk list using ipp route") {
      Given("I want to see if we hold any risk and IPP information for a bank account using ipp route")

      When("I use the IPP API to see what information we hold")

      Then("I am given the relevant risk and IPP information")
      validateIppResponse(
        checkAccountURL,
        RISKY_ACCOUNT,
        100,
        ACCOUNT_ON_WATCH_LIST,
        expectedRiskyAccountRelationships,
        requestHeaders *
      )
    }

    Scenario("[IPP.1.2] - Get IPP information for an UNKNOWN bank account which exists in IPP using ipp route") {
      Given("I want to see if we hold any risk information for a bank account using ipp route")

      When("I want to see if we hold any IPP information for an unknown bank account")

      Then("I am given the relevant risk and IPP information")
      validateIppResponse(
        checkAccountURL,
        UNKNOWN_ACCOUNT,
        0,
        ACCOUNT_NOT_ON_WATCH_LIST,
        expectedUnknownAccountRelationships,
        requestHeaders *
      )
    }

    Scenario(
      "[IPP.1.3] - Get IPP and risk information for a bank account on the risk list using \"bank-account-insights/ipp\" route"
    ) {
      Given(
        "I want to see if we hold any risk and IPP information for a bank account using \"bank-account-insights/ipp\" route"
      )

      When("I use the IPP API to see what information we hold")

      Then("I am given the relevant risk and IPP information")
      validateIppResponse(
        checkAccountURLWithRoute,
        RISKY_ACCOUNT,
        100,
        ACCOUNT_ON_WATCH_LIST,
        expectedRiskyAccountRelationships,
        requestHeaders *
      )
    }

    Scenario(
      "[IPP.1.4] - Get IPP information for an UNKNOWN bank account which exists in IPP using \"bank-account-insights/ipp\" route"
    ) {
      Given(
        "I want to see if we hold any risk information for a bank account using \"bank-account-insights/ipp\" route"
      )

      When("I want to see if we hold any IPP information for an unknown bank account")

      Then("I am given the relevant risk and IPP information")
      validateIppResponse(
        checkAccountURLWithRoute,
        UNKNOWN_ACCOUNT,
        0,
        ACCOUNT_NOT_ON_WATCH_LIST,
        expectedUnknownAccountRelationships,
        requestHeaders *
      )
    }
  }
}
