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
import uk.gov.hmrc.test.api.testdata.AccountRelationships.{RISKY_ACCOUNT_RELATIONSHIPS, UNKNOWN_ACCOUNT_RELATIONSHIPS}
import uk.gov.hmrc.test.api.testdata.BankAccounts.{RISKY_ACCOUNT, RISKY_ACCOUNT_NOT_IN_IPP, UNKNOWN_ACCOUNT}

class BankAccountIppDirectSpec extends BaseSpec with WireMockTrait {

  val checkAccountDirectURL: String = s"$ippDirectUrl/ipp"
  val authHeader: String            = "Basic YmFuay1hY2NvdW50LWluc2lnaHRzLXByb3h5OmxvY2FsLXRlc3QtdG9rZW4="
  val requestHeaders                = Seq(
    "Content-Type"  -> "application/json",
    "User-Agent"    -> "allowed-test-hmrc-service",
    "Authorization" -> authHeader
  )

  val ACCOUNT_ON_WATCH_LIST     = "ACCOUNT_ON_WATCH_LIST"
  val ACCOUNT_NOT_ON_WATCH_LIST = "ACCOUNT_NOT_ON_WATCH_LIST"

  val expectedRiskyAccountRelationships   = Seq(Json.parse(RISKY_ACCOUNT_RELATIONSHIPS))
  val expectedUnknownAccountRelationships = Seq(Json.parse(UNKNOWN_ACCOUNT_RELATIONSHIPS))

  Feature("[IPP-2] - Check the bank account IPP API directly") {

    Scenario("[IPP.2.1] - Get IPP and risk information for a bank account on the risk list") {
      Given("I want to see if we hold any risk and IPP information for a bank account")

      When("I use the IPP API to see what information we hold")

      Then("I am given the relevant risk and IPP information")
      val actual = validateIppResponse(
        checkAccountDirectURL,
        RISKY_ACCOUNT,
        100,
        ACCOUNT_ON_WATCH_LIST,
        expectedRiskyAccountRelationships,
        requestHeaders *
      )
      verifyIppAudit(actual, RISKY_ACCOUNT)
    }

    Scenario("[IPP.2.2] - Get IPP information for an UNKNOWN bank account which exists in IPP") {
      Given("I want to see if we hold any IPP information for an unknown bank account")

      When("I use the check IPP API to see what information we hold")

      Then("I am given the relevant IPP and risk information")
      val actual = validateIppResponse(
        checkAccountDirectURL,
        UNKNOWN_ACCOUNT,
        0,
        ACCOUNT_NOT_ON_WATCH_LIST,
        expectedUnknownAccountRelationships,
        requestHeaders *
      )
      verifyIppAudit(actual, UNKNOWN_ACCOUNT)
    }

    Scenario("[IPP.2.3] - Get risk information for a bank account on the risk list but doesn't exist in the IPP") {
      Given(
        "I want to see if we hold any risk information for bank account on the risk list but doesn't exist in the IPP"
      )

      When("I use the IPP API to see what information we hold")

      Then("I am given the relevant risk information only")
      validateIppResponse(
        checkAccountDirectURL,
        RISKY_ACCOUNT_NOT_IN_IPP,
        100,
        ACCOUNT_ON_WATCH_LIST,
        Seq.empty,
        requestHeaders *
      )
    }
  }
}
