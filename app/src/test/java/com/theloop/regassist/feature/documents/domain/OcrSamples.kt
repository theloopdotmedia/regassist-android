package com.theloop.regassist.feature.documents.domain

/**
 * Text as ML Kit reads it from each kind of document. The people, numbers and businesses are made
 * up; the Aadhaar and VID numbers pass the Verhoeff check, as real ones do.
 */
internal object OcrSamples {

    const val AADHAAR_NUMBER = "2345 6789 0127"
    const val VID = "9176 5432 1098 7660"

    val INVOICE = """
        SHREE GANESH MOTORS
        Authorised Two Wheeler Dealer
        GSTIN: 27AAPFU0939F1ZV
        TAX INVOICE
        Invoice No: SGM/2026/04512    Invoice Date: 28/12/2026
        Customer: RAVI KUMAR, Flat 12, Shivaji Nagar, Pune 411005
        Description            HSN        Qty    Rate         Amount
        Activa 6G DLX          87112019   1      78,500.00    78,500.00
        Chassis No: ME4JF50EKPT123456   Engine No: JF50ET1234567
        CGST @14%   10,990.00   SGST @14%   10,990.00
        Grand Total   1,00,480.00
    """.trimIndent()

    val FORM_21 = """
        FORM 21
        [See rule 47(a) and (d)]
        SALE CERTIFICATE
        (To be issued by manufacturer/dealer or officer of Defence Department for presentation
        along with the application for registration of a motor vehicle)
        Certified that HONDA ACTIVA 6G has been delivered by us to RAVI KUMAR on 28/12/2026
        Name of the buyer: RAVI KUMAR
        Son/wife/daughter of: SURESH KUMAR
        Address (Permanent): Flat 12, Shivaji Nagar, Pune 411005
        The vehicle is held under agreement of hire purchase/lease/hypothecation with: HDFC BANK
        1. Class of vehicle: Motor Cycle / Scooter
        2. Maker's name: Honda Motorcycle & Scooter India Pvt. Ltd.
        3. Chassis No.: ME4JF50EKPT123456
        4. Engine number: JF50ET1234567
        5. Horse power or cubic capacity: 109.51 cc
        6. Fuel used: Petrol
        8. Month and year of manufacture: 11/2026
        9. Seating capacity (including driver): 2
        10. Unladen weight: 106 kg
        12. Colour of the body: Pearl Precious White
        Signature of the manufacturer/dealer
    """.trimIndent()

    val FORM_22 = """
        FORM 22
        [See rules 47(g), 115, 124(2) and 127]
        INITIAL CERTIFICATE OF COMPLIANCE WITH POLLUTION
        STANDARDS, SAFETY STANDARDS OF COMPONENTS AND ROAD WORTHINESS
        (To be issued by the manufacturer)
        Certified that the following vehicle complies with the provisions of the Motor Vehicles
        Act, 1988 and the rules made thereunder, including the mass emission norms: Bharat Stage VI
        Brand name of the vehicle: HONDA ACTIVA 6G
        Chassis Number: ME4JF50EKPT123456
        Engine Number: JF50ET1234567
        Signature of manufacturer
    """.trimIndent()

    val INSURANCE = """
        Suraksha General Insurance Co. Ltd.
        CERTIFICATE OF INSURANCE CUM POLICY SCHEDULE
        Two Wheeler Package Policy
        Policy No: 3005/2026/123456789
        Name of Insured: RAVI KUMAR
        Period of Insurance: 28/12/2026 to 27/12/2027 (Own damage), 28/12/2026 to 27/12/2031 (Third party)
        Registration No: NEW
        Engine No: JF50ET1234567   Chassis No: ME4JF50EKPT123456
        Make/Model: HONDA ACTIVA 6G
        Insured Declared Value (IDV): Rs. 74,575
        Premium: Rs. 6,812
        IRDAI Registration No. 115
    """.trimIndent()

    val AADHAAR = """
        Government of India
        RAVI KUMAR
        DOB: 15/08/1990
        Male
        $AADHAAR_NUMBER
        VID : $VID
        Mera Aadhaar, Meri Pehchan
    """.trimIndent()

    val VOTER_ID = """
        ELECTION COMMISSION OF INDIA
        IDENTITY CARD
        ABC1234567
        Elector's Name: RAVI KUMAR
        Father's Name: SURESH KUMAR
        Sex: Male
        Date of Birth: 15/08/1990
    """.trimIndent()

    val PASSPORT = """
        REPUBLIC OF INDIA
        Type: P   Country Code: IND   Passport No.: K1234567
        Surname: KUMAR
        Given Name(s): RAVI
        Nationality: INDIAN
        Sex: M   Date of Birth: 15/08/1990
        Place of Birth: PUNE, MAHARASHTRA
        Date of Issue: 10/03/2020   Date of Expiry: 09/03/2030
        P<INDKUMAR<<RAVI<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<
        K1234567<8IND9008157M3003094<<<<<<<<<<<<<<<6
    """.trimIndent()

    val DRIVING_LICENCE = """
        INDIAN UNION DRIVING LICENCE
        Issued by: Transport Department, Government of Maharashtra
        DL No: MH12 20190012345
        Name: RAVI KUMAR
        S/D/W of: SURESH KUMAR
        Address: Flat 12, Shivaji Nagar, Pune 411005
        Date of Issue: 05/06/2019   Valid Till: 14/08/2040
        Class of Vehicle: MCWG, LMV
    """.trimIndent()

    val ELECTRICITY_BILL = """
        STATE ELECTRICITY DISTRIBUTION CO. LTD.
        Electricity Bill for December 2026
        Consumer No: 170012345678
        Name: RAVI KUMAR
        Address: Flat 12, Shivaji Nagar, Pune 411005
        Bill Date: 05/12/2026
        Due Date: 20/12/2026
        Units Consumed: 142
        Amount Payable: Rs. 1,230.00
    """.trimIndent()

    val RESTAURANT_BILL = """
        Hotel Sai Palace
        Table 4    Bill No: 1182
        2 x Masala Dosa     180.00
        1 x Filter Coffee    40.00
        Total               220.00
        Thank you, visit again!
    """.trimIndent()
}
