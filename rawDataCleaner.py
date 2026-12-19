import os

def clean_course_data(course_id):
    input_file = f"coursesRaw/{course_id}Courses_Raw.txt"
    output_file = f"courseLists/{course_id}Courses_List.txt"
    
    try:
        with open(input_file, 'r', encoding='utf-8') as infile:
            lines = infile.readlines()
        
        with open(output_file, 'w', encoding='utf-8') as outfile:
            
            # Extraction Logic
            line_iter = iter(lines)
            prev_line_type = 5       #1,2,3,4,5 correspond to title, description, antireq, extra info, and prereq
            

            for line in line_iter:                  # iterates lines
                line = line.strip()
                
                if "<h4>" in line:                  # Course Title Line
                    outfile.write("Prerequisites(s): None\n\n" if prev_line_type != 5 else "")
                    outfile.write(line + "\n")
                    prev_line_type = 1

                if "Course Description" in line:    #Course description line
                    outfile.write(line + "\n")
                    prev_line_type = 2
                
                if "Antirequisite(s)" in line:     # antireqs line
                    outfile.write(line + "\n")
                    antireqFlag = True
                    prev_line_type = 3

                if "Extra Information:" in line:    # extra info line
                    outfile.write("Antirequisite(s): None\n" if prev_line_type != 3 else "")
                    outfile.write(line + "\n")
                    prev_line_type = 4

                if "REQUISITES:" in line and prev_line_type != 5:           # prereqs line & previous line was not prereqs
                    outfile.write(line)
                    outfile.write("\n\n")           #end of course info
                    prev_line_type = 5
            
            if prev_line_type != 5:
                outfile.write("Prerequisites(s): None\n\n")


                """
                # Read and write the description line
                description_line = next(line_iter, "").strip()
                description_line = "Course Description: " + description_line[description_line.index("</b>")+5:]
                outfile.write(description_line)

                # Read and write antireqs
                next(line_iter, None)
                outfile.write(next(line_iter, None))

                # Read and write Extra info
                next(line_iter, None)
                outfile.write(next(line_iter, None))

                #Read and write prereqs
                for i in range(38):
                    next(line_iter, None)
                
                outfile.write(next(line_iter, None))
                """
                    
                        
                        
        print(f"Successfully read from {input_file} and wrote to {output_file}.")
        
    except FileNotFoundError:
        print(f"Error: Could not find {input_file}.")

def main():
    os.makedirs('courseLists', exist_ok=True)
    
    try:
        with open('allCourseIDs.txt', 'r', encoding='utf-8') as id_file:
            for line in id_file:
                course_id = line.strip()
                if course_id:
                    clean_course_data(course_id)
    except FileNotFoundError:
        print("Error: Could not find allCourseIDs.txt.")

if __name__ == "__main__":
    main()


