/*
 * Copyright 2024 HM Revenue & Customs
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

package uk.gov.hmrc.test.api.testdata

object BankAccounts {
  final case class BankAccount(sortCode: String, accountNumber: String) {
    def attributeId: String = s"$sortCode-$accountNumber"
  }

  val UNKNOWN_ACCOUNT: BankAccount          = BankAccount(sortCode = "404784", accountNumber = "70872490")
  val RISKY_ACCOUNT: BankAccount            = BankAccount(sortCode = "830828", accountNumber = "31857475")
  val RISKY_ACCOUNT_NOT_IN_IPP: BankAccount = BankAccount(sortCode = "393358", accountNumber = "13902323")
}
